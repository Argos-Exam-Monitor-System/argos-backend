package br.edu.argos.monitoring;

import static br.edu.argos.support.MonitoringApi.PRESET_NO_AI;
import static br.edu.argos.support.MonitoringApi.PRESET_NO_AI_NO_CHAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import br.edu.argos.monitoring.api.AlertaGerado;
import br.edu.argos.monitoring.api.PrintRegistrado;
import br.edu.argos.monitoring.api.RegistroGravado;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.MonitoringApi;
import br.edu.argos.support.MonitoringApi.Enrolled;
import br.edu.argos.support.SimulatedClient;
import br.edu.argos.support.SimulatedClient.Draft;
import br.edu.argos.support.TestBroker;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lote de eventos de ponta a ponta (SPEC-015): rota, publicação com confirmação, fila {@code
 * api.eventos.processar}, consumo, gravação, cadeia de HMAC, reaplicação da blacklist e alertas,
 * com PostgreSQL e RabbitMQ reais. O broker tem a topologia do argos-infra e a API usa um usuário
 * sem permissão de {@code configure} ({@link TestBroker}). O teste faz o papel do cliente com o
 * {@link SimulatedClient}. Dados sintéticos; as esperas do consumidor e o prazo das lacunas são
 * menores que os padrões, para o teste não demorar.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
@Import(EventBatchApiIntegrationTest.PublishedEvents.class)
class EventBatchApiIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  @Container static final TestBroker BROKER = new TestBroker();

  private static final String LISTENER = "monitoring.event-batches";
  private static final Duration FIRST_WAIT = Duration.ofMillis(500);
  private static final Duration SECOND_WAIT = Duration.ofMillis(1000);
  private static final Duration GAP_GRACE = Duration.ofSeconds(2);

  @LocalServerPort private int port;

  @Autowired private JdbcTemplate jdbc;
  @Autowired private PublishedEvents published;
  @Autowired private RabbitListenerEndpointRegistry listeners;
  @Autowired private MeterRegistry metrics;
  @Autowired private ApplicationEventPublisher applicationEvents;
  @Autowired private PlatformTransactionManager transactions;

  private MonitoringApi api;

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    BROKER.register(registry);
    registry.add(
        "argos.monitoring.retry-delays",
        () -> FIRST_WAIT.toMillis() + "ms," + SECOND_WAIT.toMillis() + "ms");
    registry.add("argos.monitoring.gap-check-interval", () -> "PT0.2S");
    registry.add("argos.monitoring.gap-grace", GAP_GRACE::toString);
    registry.add("argos.sessions.deadline-check-interval", () -> "PT1H");
    registry.add("argos.participation.presence-initial-delay", () -> "PT1H");
  }

  /** Ouvinte de teste: guarda os eventos internos publicados em transações confirmadas. */
  @TestConfiguration(proxyBeanMethods = false)
  static class PublishedEvents {

    final List<Object> events = new CopyOnWriteArrayList<>();

    @Bean
    PublishedEventsListener monitoringEventsListener() {
      return new PublishedEventsListener(events);
    }

    List<AlertaGerado> alerts(String connectionId) {
      return events.stream()
          .filter(AlertaGerado.class::isInstance)
          .map(AlertaGerado.class::cast)
          .filter(alert -> alert.connectionId().toString().equals(connectionId))
          .toList();
    }

    List<PrintRegistrado> prints(String connectionId) {
      return events.stream()
          .filter(PrintRegistrado.class::isInstance)
          .map(PrintRegistrado.class::cast)
          .filter(print -> print.connectionId().toString().equals(connectionId))
          .toList();
    }
  }

  /** Classe, e não record: o Modulith envolve os ouvintes transacionais num proxy CGLIB. */
  static class PublishedEventsListener {

    private final List<Object> events;

    PublishedEventsListener(List<Object> events) {
      this.events = events;
    }

    @TransactionalEventListener(fallbackExecution = true)
    void on(AlertaGerado event) {
      events.add(event);
    }

    @TransactionalEventListener(fallbackExecution = true)
    void on(PrintRegistrado event) {
      events.add(event);
    }
  }

  @BeforeEach
  void setUp() {
    api = new MonitoringApi(port);
    var container = listeners.getListenerContainer(LISTENER);
    if (!container.isRunning()) {
      container.start();
    }
  }

  @Test
  void businessCountersFollowNewCommittedEventsAndIgnoreRedelivery() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var accepted = metrics.counter("argos.events.accepted");
    var alerts = metrics.counter("argos.alerts.generated");
    var acceptedBefore = accepted.count();
    var alertsBefore = alerts.count();
    var body =
        SimulatedClient.batch(
            client.signed(1, Draft.record("window_focus_changed", Map.of("window_title", "Prova"))),
            client.signed(2, Draft.alert("network_changed", null, Map.of())));
    assertThat(api.events(enrolled, body).statusCode()).isEqualTo(202);
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () -> {
              assertThat(accepted.count()).isEqualTo(acceptedBefore + 2);
              assertThat(alerts.count()).isEqualTo(alertsBefore + 1);
            });
    assertThat(api.events(enrolled, body).statusCode()).isEqualTo(202);
    // Aguarda um evento posterior: garante que o reenvio já foi consumido na mesma conexão.
    var next =
        SimulatedClient.batch(client.signed(3, Draft.record("monitoring_stopped", Map.of())));
    assertThat(api.events(enrolled, next).statusCode()).isEqualTo(202);
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(() -> assertThat(accepted.count()).isEqualTo(acceptedBefore + 3));
    assertThat(alerts.count()).isEqualTo(alertsBefore + 1);
    for (var name :
        List.of("argos.events.accepted", "argos.alerts.generated", "argos.batches.rejected")) {
      assertThat(metrics.get(name).counter().getId().getTags()).isEmpty();
    }
  }

  @Test
  void rolledBackOrNonTransactionalNotificationsDoNotIncrementCounters() {
    var accepted = metrics.counter("argos.events.accepted").count();
    var alerts = metrics.counter("argos.alerts.generated").count();
    var id = UUID.randomUUID();
    var at = Instant.now();
    var alert =
        new AlertaGerado(
            id,
            id,
            id,
            id,
            AlertaGerado.Origin.CLIENT,
            "network_changed",
            false,
            null,
            null,
            null,
            at,
            at);
    var record =
        new RegistroGravado(
            id, id, id, id, AlertaGerado.Origin.CLIENT, "monitoring_started", at, at);
    new TransactionTemplate(transactions)
        .executeWithoutResult(
            status -> {
              applicationEvents.publishEvent(alert);
              applicationEvents.publishEvent(record);
              assertThat(metrics.counter("argos.events.accepted").count()).isEqualTo(accepted);
              status.setRollbackOnly();
            });
    applicationEvents.publishEvent(alert);
    applicationEvents.publishEvent(record);
    assertThat(metrics.counter("argos.events.accepted").count()).isEqualTo(accepted);
    assertThat(metrics.counter("argos.alerts.generated").count()).isEqualTo(alerts);
  }

  @Test
  void refusedBatchIsCountedOnceAndAuthenticationFailuresAreExcluded() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var counter = metrics.counter("argos.batches.rejected");
    var before = counter.count();
    var accepted = metrics.counter("argos.events.accepted").count();
    var body =
        SimulatedClient.batch(
            client.signed(1, Draft.record("monitoring_started", Map.of()).at(Instant.EPOCH)),
            client.signed(2, Draft.record("monitoring_stopped", Map.of()).at(Instant.EPOCH)));
    assertThat(api.events(enrolled, body).statusCode()).isEqualTo(422);
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(() -> assertThat(counter.count()).isEqualTo(before + 1));
    assertThat(api.events(enrolled, "{\"events\":[]}").statusCode()).isEqualTo(400);
    await()
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(() -> assertThat(counter.count()).isEqualTo(before + 2));
    assertThat(api.send("POST", enrolled.eventsPath(), null, body).statusCode()).isEqualTo(401);
    assertThat(metrics.counter("argos.events.accepted").count()).isEqualTo(accepted);
    assertThat(counter.count()).isEqualTo(before + 2);
    assertThat(api.send("GET", "/api/v1/catalog", null, null).statusCode()).isEqualTo(401);
    assertThat(counter.count()).isEqualTo(before + 2);
  }

  // ---------------------------------------------------------------- CT-055, MQ-001, NFR-19

  @Test
  @DisplayName("CT-055, MQ-001 e NFR-19 — lote confirmado pelo broker, consumido e gravado")
  void ct055Mq001Nfr19LoteAceitoEGravado() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var evidence = UUID.randomUUID();
    var sha256 = "a3f1c9e7b5d3f1a9c7e5b3d1f9a7c5e3b1d9f7a5c3e1b9d7f5a3c1e9b7d5f3a1";
    var focus = client.signed(1, Draft.record("window_focus_changed", Map.of("title", "Prova")));
    var chatGpt =
        client.signed(
            2,
            Draft.alert("process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe"))
                .withPrint(evidence, sha256));

    var response = api.events(enrolled, SimulatedClient.batch(focus, chatGpt));

    assertThat(response.statusCode()).as(response.body()).isEqualTo(202);
    var body = MonitoringApi.json(response);
    assertThat(body.path("accepted").asInt()).isEqualTo(2);
    var receivedAt = Instant.parse(body.path("received_at").asString());
    var rows = awaitClientRows(enrolled, 2);
    assertThat(rows)
        .extracting(row -> row.get("numero_sequencia"), row -> row.get("assinatura"))
        .containsExactly(tuple(1L, focus.get("hmac")), tuple(2L, chatGpt.get("hmac")));
    assertThat(rows)
        .allSatisfy(
            row -> {
              assertThat(row.get("origem")).isEqualTo("cliente");
              assertThat(((Timestamp) row.get("recebido_em")).toInstant()).isEqualTo(receivedAt);
            });
    assertThat(rows.get(0).get("classificacao")).isEqualTo("registro");
    assertThat(rows.get(1).get("classificacao")).isEqualTo("alerta");
    assertThat(rows.get(1).get("item_blacklist")).isEqualTo("ChatGPT (aplicativo)");
    assertThat(rows.get(1).get("evidencia_id")).isEqualTo(evidence);
    assertThat(rows.get(1).get("evidencia_sha256")).isEqualTo(sha256);
    assertThat(rows).noneMatch(row -> (Boolean) row.get("divergencia_classificacao"));

    // Eventos internos (Q-09): um alerta e um print, nenhum indício de manipulação.
    await()
        .atMost(Duration.ofSeconds(5))
        .until(() -> published.prints(enrolled.connectionId()).size() == 1);
    assertThat(published.alerts(enrolled.connectionId()))
        .singleElement()
        .satisfies(
            alert -> {
              assertThat(alert.origin()).isEqualTo(AlertaGerado.Origin.CLIENT);
              assertThat(alert.eventId().toString()).isEqualTo(chatGpt.get("id"));
              assertThat(alert.evidenceId()).isEqualTo(evidence);
              assertThat(alert.classificationDivergence()).isFalse();
            });
    assertThat(published.prints(enrolled.connectionId()).getFirst().evidenceSha256())
        .isEqualTo(sha256);
    assertThat(serverEvents(enrolled, "event_chain_broken")).isEmpty();
  }

  // ---------------------------------------------------------------- CT-094, NFR-20

  @Test
  @DisplayName("CT-094 e NFR-20 — sem autorização, nada é publicado nem gravado")
  void ct094Nfr20SemAutorizacaoNadaPublicado() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    api.start(session);
    var owner = api.enrollAndApprove(session);
    var pending = api.enroll(session);
    var rejected = api.enroll(session);
    api.reject(rejected);
    var client = api.client(owner);
    var body =
        SimulatedClient.batch(client.signed(1, Draft.record("monitoring_started", Map.of())));
    var notStarted = api.createSession(PRESET_NO_AI);
    var early = api.enrollAndApprove(notStarted);

    withConsumerStopped(
        () -> {
          assertThat(api.send("POST", owner.eventsPath(), null, body).statusCode()).isEqualTo(401);
          assertThat(api.send("POST", owner.eventsPath(), "abc.def.ghi", body).statusCode())
              .isEqualTo(401);
          assertThat(
                  api.send("POST", owner.eventsPath(), MonitoringApi.professorA(), body)
                      .statusCode())
              .isEqualTo(403);
          assertProblem(
              api.send("POST", owner.eventsPath(), pending.participant().token(), body), 403);
          assertProblem(api.events(pending, unsignedBatch(pending)), 403);
          assertProblem(api.events(rejected, unsignedBatch(rejected)), 403);
          var unknown =
              new Enrolled(
                  pending.participationId(), UUID.randomUUID().toString(), owner.participant());
          assertProblem(api.events(unknown, unsignedBatch(unknown)), 404);
          // Aprovada antes do início: ainda não há monitoramento (RN-06; Q-01).
          assertProblem(api.events(early, unsignedBatch(early)), 409);

          assertThat(BROKER.ready(TestBroker.QUEUE)).isZero();
        });

    assertThat(allRows(owner)).isEmpty();
    assertThat(allRows(pending)).isEmpty();
    assertThat(allRows(rejected)).isEmpty();
    assertThat(allRows(early)).isEmpty();
  }

  @Test
  @DisplayName("CA-03 — lote inválido recebe 400 por campo e não é publicado")
  void loteInvalidoNaoEPublicado() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var valid = client.signed(1, Draft.record("monitoring_started", Map.of()));

    withConsumerStopped(
        () -> {
          assertThat(errorFields(api.events(enrolled, batchWith(valid, "type", "inventado"))))
              .containsExactly("events[0].type");
          assertThat(
                  errorFields(api.events(enrolled, batchWith(valid, "type", "event_chain_broken"))))
              .containsExactly("events[0].type");
          assertThat(
                  errorFields(
                      api.events(
                          enrolled,
                          batchWith(valid, "connection_id", UUID.randomUUID().toString()))))
              .containsExactly("events[0].connection_id");
          assertThat(errorFields(api.events(enrolled, batchWith(valid, "hmac", "XYZ"))))
              .containsExactly("events[0].hmac");
          var repeated = new LinkedHashMap<>(valid);
          repeated.put("id", UUID.randomUUID().toString());
          assertThat(errorFields(api.events(enrolled, SimulatedClient.batch(valid, repeated))))
              .containsExactly("events[1].sequence");
          assertThat(
                  api.events(enrolled, batchWith(valid, "classification", "fraude")).statusCode())
              .isEqualTo(400);
          assertThat(api.events(enrolled, "{\"events\":[]}").statusCode()).isEqualTo(400);

          assertThat(BROKER.ready(TestBroker.QUEUE)).isZero();
        });

    assertThat(allRows(enrolled)).isEmpty();
  }

  // ---------------------------------------------------------------- MQ-002, MQ-004, DER-007

  @Test
  @DisplayName("MQ-002, MQ-004, DER-007 e NFR-07 — o mesmo lote e a mesma mensagem gravam uma vez")
  void mq002Mq004Der007Nfr07GravaUmaVez() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var body =
        SimulatedClient.batch(
            client.signed(
                1,
                Draft.alert(
                    "process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe"))),
            client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova"))));

    withConsumerStopped(
        () -> {
          assertThat(api.events(enrolled, body).statusCode()).isEqualTo(202);
          // A mesma mensagem entregue duas vezes, como numa reentrega depois de ack perdido.
          var admin = BROKER.admin();
          var message = admin.receive(TestBroker.QUEUE, 5_000);
          assertThat(message).isNotNull();
          admin.send("argos.api", TestBroker.QUEUE, message);
          admin.send("argos.api", TestBroker.QUEUE, message);
          // O mesmo lote reenviado pelo cliente sem ter recebido o 202.
          assertThat(api.events(enrolled, body).statusCode()).isEqualTo(202);
          await().atMost(Duration.ofSeconds(5)).until(() -> BROKER.ready(TestBroker.QUEUE) == 3);
        });

    await()
        .atMost(Duration.ofSeconds(15))
        .until(() -> BROKER.ready(TestBroker.QUEUE) == 0 && clientRows(enrolled).size() == 2);
    await()
        .during(Duration.ofSeconds(1))
        .atMost(Duration.ofSeconds(5))
        .until(() -> clientRows(enrolled).size() == 2);
    assertThat(published.alerts(enrolled.connectionId())).hasSize(1);
    assertThat(serverEvents(enrolled, "event_chain_broken")).isEmpty();
  }

  // ---------------------------------------------------------------- DER-006

  @Test
  @DisplayName("DER-006 — mesma sequência com outro id não é gravada e vira event_chain_broken")
  void der006SequenciaReutilizada() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var first = client.signed(1, Draft.record("monitoring_started", Map.of()));
    assertThat(api.events(enrolled, SimulatedClient.batch(first)).statusCode()).isEqualTo(202);
    awaitClientRows(enrolled, 1);
    var reused = client.signed(1, Draft.record("window_focus_changed", Map.of("title", "Prova")));

    assertThat(api.events(enrolled, SimulatedClient.batch(reused)).statusCode()).isEqualTo(202);
    assertThat(api.events(enrolled, SimulatedClient.batch(reused)).statusCode()).isEqualTo(202);

    await()
        .atMost(Duration.ofSeconds(10))
        .until(() -> chainBroken(enrolled, "sequence_reused").size() == 1);
    await()
        .during(Duration.ofSeconds(1))
        .atMost(Duration.ofSeconds(5))
        .until(() -> chainBroken(enrolled, "sequence_reused").size() == 1);
    var data = chainBroken(enrolled, "sequence_reused").getFirst();
    assertThat(data.path("sequence").asLong()).isEqualTo(1);
    assertThat(data.path("event_id").asString()).isEqualTo(first.get("id"));
    assertThat(data.path("rejected_event_id").asString()).isEqualTo(reused.get("id"));
    assertThat(clientRows(enrolled))
        .singleElement()
        .satisfies(row -> assertThat(row.get("id").toString()).isEqualTo(first.get("id")));
  }

  // ---------------------------------------------------------------- MQ-003

  @Test
  @DisplayName("MQ-003 — com o consumidor parado, o lote fica na fila e é gravado na volta")
  void mq003ConsumidorParado() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var body =
        SimulatedClient.batch(
            client.signed(1, Draft.record("monitoring_started", Map.of())),
            client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova"))));

    withConsumerStopped(
        () -> {
          assertThat(api.events(enrolled, body).statusCode()).isEqualTo(202);
          // A confirmação garante a mensagem na fila antes do 202 (MQ-001).
          assertThat(BROKER.ready(TestBroker.QUEUE)).isEqualTo(1);
          assertThat(allRows(enrolled)).isEmpty();
        });

    assertThat(awaitClientRows(enrolled, 2)).hasSize(2);
  }

  // ---------------------------------------------------------------- MQ-005

  @Test
  @DisplayName("MQ-005 — lotes fora de ordem ficam ordenáveis e a cadeia confere sem alerta falso")
  void mq005ForaDeOrdem() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var events =
        List.of(
            client.signed(1, Draft.record("monitoring_started", Map.of())),
            client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova"))),
            client.signed(3, Draft.record("process_started", Map.of("name", "editor.exe"))),
            client.signed(4, Draft.record("process_ended", Map.of("name", "editor.exe"))));

    assertThat(
            api.events(enrolled, SimulatedClient.batch(events.get(2), events.get(3))).statusCode())
        .isEqualTo(202);
    awaitClientRows(enrolled, 2);
    assertThat(
            api.events(enrolled, SimulatedClient.batch(events.get(0), events.get(1))).statusCode())
        .isEqualTo(202);

    var rows = awaitClientRows(enrolled, 4);
    assertThat(rows)
        .extracting(row -> row.get("id").toString())
        .containsExactly(
            events.stream().map(event -> (String) event.get("id")).toArray(String[]::new));
    // Depois do prazo das lacunas: nem lacuna nem HMAC inválido (Q-06, P-04).
    await()
        .during(GAP_GRACE.plusSeconds(1))
        .atMost(GAP_GRACE.plusSeconds(5))
        .until(() -> serverEvents(enrolled, "event_chain_broken").isEmpty());
  }

  // ---------------------------------------------------------------- MQ-009

  @Test
  @DisplayName("MQ-009 — três falhas com as esperas vão para a DLQ sem bloquear a fila")
  void mq009TresFalhasDlq() throws Exception {
    var poisonId = UUID.randomUUID().toString();
    var unknownConnection = UUID.randomUUID().toString();
    var poison =
        """
        {"connection_id":"%s","received_at":"%s","events":[%s]}
        """
            .formatted(
                unknownConnection,
                Instant.now().truncatedTo(ChronoUnit.MICROS),
                JsonMapper.builder()
                    .build()
                    .writeValueAsString(
                        SimulatedClient.withoutKey(unknownConnection)
                            .unsigned(1, Draft.record("monitoring_started", Map.of()))));
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var valid =
        SimulatedClient.batch(client.signed(1, Draft.record("monitoring_started", Map.of())));

    var sentAt = System.nanoTime();
    BROKER.admin().send("argos.api", TestBroker.QUEUE, message(poison, poisonId));
    // Outro lote, publicado depois, é processado enquanto a mensagem com falha espera.
    assertThat(api.events(enrolled, valid).statusCode()).isEqualTo(202);
    awaitClientRows(enrolled, 1);
    var storedAfter = Duration.ofNanos(System.nanoTime() - sentAt);

    var dead = new Message[1];
    await()
        .atMost(Duration.ofSeconds(20))
        .pollInterval(Duration.ofMillis(50))
        .until(() -> (dead[0] = BROKER.takeFromDlq(poisonId)) != null);
    var deadAfter = Duration.ofNanos(System.nanoTime() - sentAt);

    assertThat(deadAfter).isGreaterThanOrEqualTo(FIRST_WAIT.plus(SECOND_WAIT));
    assertThat(storedAfter).isLessThan(deadAfter);
    var death = dead[0].getMessageProperties().getXDeathHeader().getFirst();
    assertThat(death.get("reason")).hasToString("delivery_limit");
    assertThat(death.get("queue")).hasToString(TestBroker.QUEUE);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM eventos WHERE conexao_id = ?::uuid",
                Integer.class,
                unknownConnection))
        .isZero();

    // Mensagem ilegível não tem como dar certo: vai direto, sem as esperas.
    var unreadableId = UUID.randomUUID().toString();
    var unreadableSentAt = System.nanoTime();
    BROKER.admin().send("argos.api", TestBroker.QUEUE, message("{", unreadableId));
    var rejected = new Message[1];
    await()
        .atMost(Duration.ofSeconds(10))
        .pollInterval(Duration.ofMillis(50))
        .until(() -> (rejected[0] = BROKER.takeFromDlq(unreadableId)) != null);
    assertThat(Duration.ofNanos(System.nanoTime() - unreadableSentAt)).isLessThan(FIRST_WAIT);
    assertThat(rejected[0].getMessageProperties().getXDeathHeader().getFirst().get("reason"))
        .hasToString("rejected");
  }

  // ---------------------------------------------------------------- CT-053, CT-057, MQ-011, TRN-08

  @Test
  @DisplayName(
      "CT-053, CT-057, MQ-011 e TRN-08 — reaplicação da versão do evento, sinal geral e"
          + " divergência, sem ação automática")
  void ct053Ct057Mq011Trn08Classificacao() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    // A versão 1 é "sem IA"; a 2, vigente, inclui os programas de comunicação.
    api.changePreset(session, PRESET_NO_AI_NO_CHAT);
    api.start(session);
    var enrolled = api.enrollAndApprove(session);
    var client = api.client(enrolled);
    var events =
        List.of(
            client.signed(
                1,
                Draft.alert(
                        "process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe"))
                    .withVersion(2)),
            client.signed(
                2, Draft.record("process_started", Map.of("name", "notepad.exe")).withVersion(2)),
            client.signed(
                3, Draft.record("process_started", Map.of("name", "chatgpt.exe")).withVersion(2)),
            client.signed(
                4,
                Draft.alert("process_started", "Editor", Map.of("name", "editor.exe"))
                    .withVersion(2)),
            client.signed(5, Draft.record("virtual_machine_detected", Map.of()).withVersion(2)),
            client.signed(
                6, Draft.record("process_started", Map.of("name", "Discord.exe")).withVersion(1)),
            client.signed(
                7, Draft.record("process_started", Map.of("name", "Discord.exe")).withVersion(2)));

    assertThat(api.events(enrolled, SimulatedClient.batch(events)).statusCode()).isEqualTo(202);

    var rows = awaitClientRows(enrolled, 7);
    assertThat(rows)
        .extracting(
            row -> row.get("numero_sequencia"),
            row -> row.get("classificacao"),
            row -> row.get("divergencia_classificacao"))
        .containsExactly(
            tuple(1L, "alerta", false),
            tuple(2L, "registro", false),
            tuple(3L, "registro", true),
            tuple(4L, "alerta", true),
            tuple(5L, "registro", true),
            tuple(6L, "registro", false),
            tuple(7L, "registro", true));
    await()
        .atMost(Duration.ofSeconds(5))
        .until(() -> published.alerts(enrolled.connectionId()).size() == 5);
    var alerts = published.alerts(enrolled.connectionId());
    assertThat(alerts)
        .extracting(alert -> alert.eventId().toString())
        .containsExactlyInAnyOrder(
            (String) events.get(0).get("id"),
            (String) events.get(2).get("id"),
            (String) events.get(3).get("id"),
            (String) events.get(4).get("id"),
            (String) events.get(6).get("id"));
    assertThat(alertFor(alerts, events.get(2)).serverBlacklistItem())
        .isEqualTo("ChatGPT (aplicativo)");
    assertThat(alertFor(alerts, events.get(6)).serverBlacklistItem()).isEqualTo("Discord");
    assertThat(alertFor(alerts, events.get(3)).serverBlacklistItem()).isNull();
    // TRN-08: nenhum evento muda a participação; tudo fica para análise humana.
    assertThat(participationStatus(enrolled)).isEqualTo("confirmado");
    assertThat(serverEvents(enrolled, "event_chain_broken")).isEmpty();
  }

  // ---------------------------------------------------------------- NFR-21, TRN-17

  @Test
  @DisplayName("NFR-21 e TRN-17 — HMAC alterado e evento removido viram event_chain_broken")
  void nfr21Trn17HmacInvalidoELacuna() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var first = client.signed(1, Draft.record("monitoring_started", Map.of()));
    var altered =
        client.tampered(
            2,
            Draft.record("process_started", Map.of("name", "editor.exe")),
            Map.of("name", "ChatGPT.exe"));
    var third = client.signed(3, Draft.record("window_focus_changed", Map.of("title", "Prova")));
    client.signed(4, Draft.record("process_ended", Map.of("name", "editor.exe")));
    var fifth = client.signed(5, Draft.record("monitoring_stopped", Map.of()));

    assertThat(api.events(enrolled, SimulatedClient.batch(first, altered, third)).statusCode())
        .isEqualTo(202);
    // O evento 4 foi removido da fila local.
    assertThat(api.events(enrolled, SimulatedClient.batch(fifth)).statusCode()).isEqualTo(202);

    awaitClientRows(enrolled, 4);
    await()
        .atMost(Duration.ofSeconds(10))
        .until(() -> chainBroken(enrolled, "invalid_hmac").size() == 1);
    assertThat(chainBroken(enrolled, "invalid_hmac").getFirst().path("sequence").asLong())
        .isEqualTo(2);
    await()
        .atMost(GAP_GRACE.plusSeconds(10))
        .until(() -> chainBroken(enrolled, "sequence_gap").size() == 1);
    var gap = chainBroken(enrolled, "sequence_gap").getFirst();
    assertThat(gap.path("missing_from").asLong()).isEqualTo(4);
    assertThat(gap.path("missing_to").asLong()).isEqualTo(4);
    await()
        .during(Duration.ofSeconds(1))
        .atMost(Duration.ofSeconds(5))
        .until(() -> serverEvents(enrolled, "event_chain_broken").size() == 2);
    // O evento alterado fica gravado: é fato observado; o indício vai para análise (RN-17).
    assertThat(clientRows(enrolled)).hasSize(4);
    assertThat(serverEvents(enrolled, "event_chain_broken"))
        .allSatisfy(row -> assertThat(row.get("classificacao")).isEqualTo("alerta"));
    await()
        .atMost(Duration.ofSeconds(5))
        .until(() -> published.alerts(enrolled.connectionId()).size() == 2);
    assertThat(participationStatus(enrolled)).isEqualTo("confirmado");
  }

  // ---------------------------------------------------------------- CT-097

  @Test
  @DisplayName("CT-097 — recuo da última sequência no heartbeat vira event_chain_broken uma vez")
  void ct097RecuoNoHeartbeat() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    api.client(enrolled);

    assertThat(api.heartbeat(enrolled, 5, true).statusCode()).isEqualTo(200);
    assertThat(api.heartbeat(enrolled, 3, true).statusCode()).isEqualTo(200);
    assertThat(api.heartbeat(enrolled, 3, true).statusCode()).isEqualTo(200);

    var regressions = chainBroken(enrolled, "sequence_regressed");
    assertThat(regressions).hasSize(1);
    assertThat(regressions.getFirst().path("previous_last_sequence").asLong()).isEqualTo(5);
    assertThat(regressions.getFirst().path("reported_last_sequence").asLong()).isEqualTo(3);
    assertThat(published.alerts(enrolled.connectionId()))
        .singleElement()
        .satisfies(alert -> assertThat(alert.type()).isEqualTo("event_chain_broken"));
    assertThat(participationStatus(enrolled)).isEqualTo("confirmado");
  }

  // ---------------------------------------------------------------- PT-PD-06 (rede)

  @Test
  @DisplayName(
      "PT-PD-06 — eventos sem HMAC depois de reinício sem rede: client_restarted_offline por"
          + " trecho, lacuna sinalizada e nova cadeia com a chave nova")
  void eventosSemHmacDepoisDeReinicio() throws Exception {
    var enrolled = startedParticipation(PRESET_NO_AI);
    var client = api.client(enrolled);
    var signed =
        SimulatedClient.batch(
            client.signed(1, Draft.record("monitoring_started", Map.of())),
            client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova"))));
    var offline =
        SimulatedClient.batch(
            client.unsigned(3, Draft.record("monitoring_started", Map.of())),
            client.unsigned(4, Draft.record("process_started", Map.of("name", "editor.exe"))),
            client.unsigned(6, Draft.record("process_ended", Map.of("name", "editor.exe"))));

    assertThat(api.events(enrolled, signed).statusCode()).isEqualTo(202);
    assertThat(api.events(enrolled, offline).statusCode()).isEqualTo(202);
    awaitClientRows(enrolled, 5);
    api.renewKey(client, enrolled, 6);
    var renewed =
        SimulatedClient.batch(
            client.signed(7, Draft.record("window_focus_changed", Map.of("title", "Prova"))));
    assertThat(api.events(enrolled, renewed).statusCode()).isEqualTo(202);

    var rows = awaitClientRows(enrolled, 6);
    assertThat(rows)
        .extracting(row -> row.get("numero_sequencia"), row -> row.get("assinatura") == null)
        .containsExactly(
            tuple(1L, false),
            tuple(2L, false),
            tuple(3L, true),
            tuple(4L, true),
            tuple(6L, true),
            tuple(7L, false));
    var restarts =
        serverEvents(enrolled, "client_restarted_offline").stream()
            .map(row -> ApiHttpTest.json((String) row.get("dados")))
            .toList();
    assertThat(restarts)
        .extracting(
            data -> data.path("unsigned_events").asLong(),
            data -> data.path("from_sequence").asLong(),
            data -> data.path("to_sequence").asLong())
        .containsExactlyInAnyOrder(tuple(2L, 3L, 4L), tuple(1L, 6L, 6L));
    await()
        .atMost(GAP_GRACE.plusSeconds(10))
        .until(() -> chainBroken(enrolled, "sequence_gap").size() == 1);
    assertThat(chainBroken(enrolled, "sequence_gap").getFirst().path("missing_from").asLong())
        .isEqualTo(5);
    assertThat(chainBroken(enrolled, "invalid_hmac")).isEmpty();
  }

  // ---------------------------------------------------------------- CT-095, NFR-24

  @Test
  @DisplayName(
      "CT-095 e NFR-24 — evento anterior ao fim enviado depois é aceito; posterior ao fim e"
          + " anterior ao início são recusados")
  void ct095Nfr24JanelaDaSessao() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    api.start(session);
    var enrolled = api.enrollAndApprove(session);
    var client = api.client(enrolled);
    var beforeStart =
        client.signed(1, Draft.record("monitoring_started", Map.of()).at(hoursAgo(1)));
    assertProblem(api.events(enrolled, SimulatedClient.batch(beforeStart)), 422);

    var beforeEnd = client.signed(1, Draft.record("monitoring_started", Map.of()));
    api.end(session);
    // O próximo evento ocorre depois do fim da sessão e da conexão.
    Thread.sleep(1_100);
    var afterEnd = client.signed(2, Draft.record("window_focus_changed", Map.of("title", "x")));

    assertThat(api.events(enrolled, SimulatedClient.batch(beforeEnd)).statusCode()).isEqualTo(202);
    var late = api.events(enrolled, SimulatedClient.batch(afterEnd));

    assertThat(errorFields(late, 422)).containsExactly("events[0].occurred_at");
    var rows = awaitClientRows(enrolled, 1);
    assertThat(rows.getFirst().get("id").toString()).isEqualTo(beforeEnd.get("id"));
    await()
        .during(Duration.ofSeconds(1))
        .atMost(Duration.ofSeconds(5))
        .until(() -> clientRows(enrolled).size() == 1);
  }

  // ---------------------------------------------------------------- apoio

  private Enrolled startedParticipation(String presetId) throws Exception {
    var session = api.createSession(presetId);
    api.start(session);
    return api.enrollAndApprove(session);
  }

  private interface ThrowingRunnable {
    void run() throws Exception;
  }

  private void withConsumerStopped(ThrowingRunnable action) throws Exception {
    var container = listeners.getListenerContainer(LISTENER);
    container.stop();
    try {
      action.run();
    } finally {
      container.start();
    }
  }

  private static String unsignedBatch(Enrolled enrolled) {
    return SimulatedClient.batch(
        SimulatedClient.withoutKey(enrolled.connectionId())
            .unsigned(1, Draft.record("monitoring_started", Map.of())));
  }

  private static String batchWith(Map<String, Object> event, String field, Object value) {
    var changed = new LinkedHashMap<>(event);
    changed.put(field, value);
    return SimulatedClient.batch(changed);
  }

  private static Message message(String body, String messageId) {
    var properties = new MessageProperties();
    properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
    properties.setMessageId(messageId);
    return new Message(body.getBytes(StandardCharsets.UTF_8), properties);
  }

  private static AlertaGerado alertFor(List<AlertaGerado> alerts, Map<String, Object> event) {
    return alerts.stream()
        .filter(alert -> alert.eventId().toString().equals(event.get("id")))
        .findFirst()
        .orElseThrow();
  }

  private static void assertProblem(HttpResponse<String> response, int status) {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
  }

  private static List<String> errorFields(HttpResponse<String> response) {
    return errorFields(response, 400);
  }

  private static List<String> errorFields(HttpResponse<String> response, int status) {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
    var fields = new ArrayList<String>();
    MonitoringApi.json(response)
        .path("errors")
        .forEach(error -> fields.add(error.path("field").asString()));
    return fields;
  }

  private static Instant hoursAgo(int hours) {
    return Instant.now().minus(Duration.ofHours(hours)).truncatedTo(ChronoUnit.SECONDS);
  }

  private List<Map<String, Object>> awaitClientRows(Enrolled enrolled, int count) {
    await().atMost(Duration.ofSeconds(15)).until(() -> clientRows(enrolled).size() >= count);
    var rows = clientRows(enrolled);
    assertThat(rows).hasSize(count);
    return rows;
  }

  private List<Map<String, Object>> clientRows(Enrolled enrolled) {
    return jdbc.queryForList(
        "SELECT id, origem::text AS origem, numero_sequencia, classificacao::text AS"
            + " classificacao, divergencia_classificacao, item_blacklist, blacklist_versao,"
            + " assinatura, ocorrido_em, recebido_em, evidencia_id, evidencia_sha256"
            + " FROM eventos WHERE conexao_id = ?::uuid AND origem = 'cliente'"
            + " ORDER BY numero_sequencia",
        enrolled.connectionId());
  }

  private List<Map<String, Object>> allRows(Enrolled enrolled) {
    return jdbc.queryForList(
        "SELECT id FROM eventos WHERE conexao_id = ?::uuid AND tipo_evento <> 'hmac_key_reissued'",
        enrolled.connectionId());
  }

  private List<Map<String, Object>> serverEvents(Enrolled enrolled, String type) {
    return jdbc.queryForList(
        "SELECT id, classificacao::text AS classificacao, dados_evento::text AS dados"
            + " FROM eventos WHERE conexao_id = ?::uuid AND origem = 'servidor'"
            + " AND tipo_evento = ? ORDER BY recebido_em",
        enrolled.connectionId(),
        type);
  }

  private List<JsonNode> chainBroken(Enrolled enrolled, String reason) {
    return serverEvents(enrolled, "event_chain_broken").stream()
        .map(row -> ApiHttpTest.json((String) row.get("dados")))
        .filter(data -> data.path("reason").asString().equals(reason))
        .toList();
  }

  private String participationStatus(Enrolled enrolled) {
    return jdbc.queryForObject(
        "SELECT status_participacao::text FROM participacoes WHERE id = ?::uuid",
        String.class,
        enrolled.participationId());
  }
}
