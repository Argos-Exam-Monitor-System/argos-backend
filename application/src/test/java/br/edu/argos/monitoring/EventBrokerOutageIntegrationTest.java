package br.edu.argos.monitoring;

import static br.edu.argos.support.MonitoringApi.PRESET_NO_AI;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.MonitoringApi;
import br.edu.argos.support.MonitoringApi.Enrolled;
import br.edu.argos.support.SimulatedClient;
import br.edu.argos.support.SimulatedClient.Draft;
import br.edu.argos.support.TestBroker;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Broker indisponível e sobrecarga (MQ-007, MQ-010; SPEC-015, seção 7.4, Q-03), com um broker só
 * deste teste, que é parado e pausado. Um lote em voo por vez e 2 s de espera pela confirmação,
 * para o teste não demorar. Dados sintéticos.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class EventBrokerOutageIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  @Container static final TestBroker BROKER = new TestBroker();

  @LocalServerPort private int port;

  @Autowired private JdbcTemplate jdbc;
  @Autowired private MeterRegistry metrics;

  private MonitoringApi api;

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    BROKER.register(registry);
    registry.add("argos.monitoring.max-in-flight-batches", () -> "1");
    registry.add("argos.monitoring.publish-confirm-timeout", () -> "PT2S");
    registry.add("argos.sessions.deadline-check-interval", () -> "PT1H");
    registry.add("argos.participation.presence-initial-delay", () -> "PT1H");
  }

  @BeforeEach
  void setUp() {
    api = new MonitoringApi(port);
  }

  @Test
  @DisplayName("MQ-007 — broker parado: 503 com Retry-After; com o broker de volta, o lote entra")
  void mq007BrokerParado() throws Exception {
    var enrolled = startedParticipation();
    var client = api.client(enrolled);
    var body =
        SimulatedClient.batch(
            client.signed(1, Draft.record("monitoring_started", Map.of())),
            client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova"))));

    BROKER.stopApp();
    try {
      var acceptedBefore = metrics.counter("argos.events.accepted").count();
      var rejectedBefore = metrics.counter("argos.batches.rejected").count();
      var refused = api.events(enrolled, body);

      assertThat(refused.statusCode()).as(refused.body()).isEqualTo(503);
      assertThat(refused.headers().firstValue("Retry-After")).hasValue("10");
      assertThat(metrics.counter("argos.events.accepted").count()).isEqualTo(acceptedBefore);
      await()
          .atMost(Duration.ofSeconds(5))
          .untilAsserted(
              () ->
                  assertThat(metrics.counter("argos.batches.rejected").count())
                      .isEqualTo(rejectedBefore + 1));
      // A API continua de pé; só o lote depende do broker (management.health.rabbit desligado).
      assertThat(api.send("GET", "/actuator/health", null, null).statusCode()).isEqualTo(200);
    } finally {
      BROKER.startApp();
    }

    // O cliente reenvia o mesmo lote, que é aceito e gravado uma vez (NFR-19, NFR-07).
    await()
        .atMost(Duration.ofSeconds(30))
        .pollInterval(Duration.ofMillis(500))
        .until(() -> api.events(enrolled, body).statusCode() == 202);
    await().atMost(Duration.ofSeconds(30)).until(() -> clientRows(enrolled).size() == 2);
    await()
        .during(Duration.ofSeconds(1))
        .atMost(Duration.ofSeconds(5))
        .until(() -> clientRows(enrolled).size() == 2);
  }

  @Test
  @DisplayName(
      "MQ-010 — broker sem confirmar: 503 com Retry-After; acima do limite em voo, 429; o lote"
          + " reenviado entra uma vez")
  void mq010SemConfirmacaoESobrecarga() throws Exception {
    var enrolled = startedParticipation();
    var client = api.client(enrolled);
    // Um lote antes da pausa deixa um canal aberto, para a publicação não esperar a abertura.
    var acceptedBeforeWarmup = metrics.counter("argos.events.accepted").count();
    assertThat(
            api.events(
                    enrolled,
                    SimulatedClient.batch(
                        client.signed(1, Draft.record("monitoring_started", Map.of()))))
                .statusCode())
        .isEqualTo(202);
    await().atMost(Duration.ofSeconds(15)).until(() -> clientRows(enrolled).size() == 1);
    var body =
        SimulatedClient.batch(
            client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova"))));

    HttpResponse<String> unconfirmed;
    HttpResponse<String> overloaded;
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () ->
                assertThat(metrics.counter("argos.events.accepted").count())
                    .isEqualTo(acceptedBeforeWarmup + 1));
    var acceptedBeforePause = metrics.counter("argos.events.accepted").count();
    var rejectedBeforePause = metrics.counter("argos.batches.rejected").count();
    BROKER.pause();
    try {
      var waiting = CompletableFuture.supplyAsync(() -> send(enrolled, body));
      Thread.sleep(500);
      overloaded = api.events(enrolled, body);
      unconfirmed = waiting.get(20, TimeUnit.SECONDS);
      // Enquanto o broker está pausado, não houve consumo/commit do evento sem confirmação.
      assertThat(metrics.counter("argos.events.accepted").count()).isEqualTo(acceptedBeforePause);
    } finally {
      BROKER.unpause();
    }

    assertThat(overloaded.statusCode()).as(overloaded.body()).isEqualTo(429);
    assertThat(overloaded.headers().firstValue("Retry-After")).hasValue("5");
    assertThat(unconfirmed.statusCode()).as(unconfirmed.body()).isEqualTo(503);
    assertThat(unconfirmed.headers().firstValue("Retry-After")).hasValue("10");
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () ->
                assertThat(metrics.counter("argos.batches.rejected").count())
                    .isEqualTo(rejectedBeforePause + 2));

    // Sem 202 o cliente mantém o lote e reenvia; a mensagem sem confirmação pode ter chegado,
    // e o consumo idempotente grava o evento uma vez (MQ-004, NFR-07).
    await()
        .atMost(Duration.ofSeconds(30))
        .pollInterval(Duration.ofMillis(500))
        .until(() -> send(enrolled, body).statusCode() == 202);
    await().atMost(Duration.ofSeconds(30)).until(() -> clientRows(enrolled).size() == 2);
    await()
        .during(Duration.ofSeconds(1))
        .atMost(Duration.ofSeconds(5))
        .until(() -> clientRows(enrolled).size() == 2);
  }

  private Enrolled startedParticipation() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    api.start(session);
    return api.enrollAndApprove(session);
  }

  private HttpResponse<String> send(Enrolled enrolled, String body) {
    try {
      return api.events(enrolled, body);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private List<Map<String, Object>> clientRows(Enrolled enrolled) {
    return jdbc.queryForList(
        "SELECT id FROM eventos WHERE conexao_id = ?::uuid AND origem = 'cliente'",
        enrolled.connectionId());
  }
}
