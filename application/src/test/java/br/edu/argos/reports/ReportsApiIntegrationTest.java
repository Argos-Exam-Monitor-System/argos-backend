package br.edu.argos.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.MonitoringApi;
import br.edu.argos.support.SseStream;
import br.edu.argos.support.TestBroker;
import br.edu.argos.support.TestStorage;
import br.edu.argos.support.TestUsers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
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
import tools.jackson.databind.JsonNode;

/**
 * Relatórios na API com PostgreSQL, RabbitMQ e MinIO (SPEC-022, seção 9, Q-14). O teste faz o papel
 * do Serviço de Relatórios: lê o pedido em {@code api.relatorios.gerar}, registra a reserva pelas
 * rotas internas reais (V5), grava um PDF sintético no MinIO e publica a conclusão em {@code
 * argos.relatorios}. Usuários, sessões e PDFs são sintéticos.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class ReportsApiIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  @Container static final TestBroker BROKER = new TestBroker();

  @Container static final TestStorage STORAGE = new TestStorage();

  private static final String REQUESTS = "api.relatorios.gerar";
  private static final String COMPLETIONS = "api.relatorios.concluidos";
  private static final String COMPLETIONS_DLQ = "api.relatorios.concluidos.dlq";
  private static final String KEY = UUID.randomUUID().toString();
  private static final HttpClient CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private static final Duration WAIT = Duration.ofSeconds(20);

  @LocalServerPort private int port;
  @Autowired private JdbcTemplate jdbc;

  private MonitoringApi api;
  private final List<SseStream> streams = new ArrayList<>();

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    BROKER.register(registry);
    STORAGE.register(registry);
    registry.add("ARGOS_REPORT_RESERVATION_API_KEY", () -> KEY);
    registry.add("argos.reports.retry-delays", () -> "200ms,400ms");
    registry.add("argos.reports.publication-retry-interval", () -> "PT0.5S");
    registry.add("argos.reports.publication-retry-age", () -> "PT2S");
    registry.add("argos.reports.storage.timeout", () -> "PT2S");
    registry.add("argos.reports.max-download-size", () -> "1KB");
    registry.add("argos.sessions.deadline-check-interval", () -> "PT1H");
    registry.add("argos.participation.presence-initial-delay", () -> "PT1H");
  }

  @BeforeEach
  void setUp() {
    api = new MonitoringApi(port);
  }

  @AfterEach
  void closeStreams() {
    streams.forEach(SseStream::close);
  }

  // ------------------------------------------------------------- pedido, fila, estados e download

  @Test
  @DisplayName(
      "CT-063, MQ-006, MQ-012, CT-065 e RPT-005 — geral de sessão finalizada: 202 na hora, pedido"
          + " na fila, processing, ready, download e stream")
  void generalReportOfAFinishedSessionGoesThroughEveryState() throws Exception {
    var session = api.createSession(MonitoringApi.PRESET_NO_AI);
    api.start(session);
    api.end(session);
    var stream = stream(session.id(), MonitoringApi.professorA());

    var started = System.nanoTime();
    var response = post(session.id(), "{\"type\":\"general\"}", MonitoringApi.professorA());
    assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(1));
    assertThat(response.statusCode()).as(response.body()).isEqualTo(202);
    var report = ApiHttpTest.json(response.body());
    var id = report.path("id").asString();
    assertThat(response.headers().firstValue("Location")).hasValue("/api/v1/reports/" + id);
    assertThat(report.path("status").asString()).isEqualTo("pending");
    assertThat(report.path("type").asString()).isEqualTo("general");
    assertThat(report.path("session_id").asString()).isEqualTo(session.id());
    assertThat(report.has("participation_id")).isFalse();
    assertThat(report.path("requested_by").asString()).isEqualTo(userId(TestUsers.PROFESSOR_A));

    // MQ-006: o pedido sai depois do commit, persistente e com message_id igual ao report_id.
    var request = takeRequest(id);
    var properties = request.getMessageProperties();
    assertThat(properties.getMessageId()).isEqualTo(id);
    assertThat(properties.getContentType()).isEqualTo(MessageProperties.CONTENT_TYPE_JSON);
    assertThat(properties.getReceivedDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
    var body = ApiHttpTest.json(new String(request.getBody(), StandardCharsets.UTF_8));
    assertThat(body.path("report_id").asString()).isEqualTo(id);
    assertThat(body.path("session_id").asString()).isEqualTo(session.id());
    assertThat(body.path("type").asString()).isEqualTo("general");
    assertThat(body.path("requested_by").asString()).isEqualTo(userId(TestUsers.PROFESSOR_A));
    assertThat(Instant.parse(body.path("requested_at").asString()))
        .isEqualTo(Instant.parse(report.path("requested_at").asString()));
    assertThat(body.has("participation_id")).isFalse();
    assertThat(get(id, MonitoringApi.professorA()).path("status").asString()).isEqualTo("pending");

    complete(id, "{\"report_id\":\"%s\",\"status\":\"processing\"}".formatted(id), null);
    var processing = awaitStatus(id, "processing");
    assertThat(processing.path("processing_started_at").asString()).isNotBlank();
    assertThat(download(id, MonitoringApi.professorA()).statusCode()).isEqualTo(409);

    var pdf = pdf();
    var receipt = reserveReady(id, session.id(), pdf, 3);
    STORAGE.put(storageKey(session.id(), id), pdf);
    complete(id, ready(id, session.id(), pdf, 3), receipt);
    var ready = awaitStatus(id, "ready");
    assertThat(ready.path("pages").asInt()).isEqualTo(3);
    assertThat(ready.path("sha256").asString()).isEqualTo(sha256(pdf));
    assertThat(ready.path("generated_at").asString()).isNotBlank();
    assertThat(ready.has("storage_key")).isFalse();
    assertThat(ready.has("error")).isFalse();

    var file = download(id, MonitoringApi.professorA());
    assertThat(file.statusCode()).isEqualTo(200);
    assertThat(file.body()).isEqualTo(pdf);
    assertThat(file.headers().firstValue("Content-Type")).hasValue("application/pdf");
    assertThat(file.headers().firstValue("Content-Length")).hasValue(String.valueOf(pdf.length));
    assertThat(file.headers().firstValue("Cache-Control")).hasValue("no-store");
    assertThat(file.headers().firstValue("Content-Disposition"))
        .hasValue("attachment; filename=\"relatorio-" + id + ".pdf\"");

    // Q-10: pending, processing e ready, nessa ordem, na mensagem relatorio.
    stream.await("relatorio", data -> "ready".equals(data.path("status").asString()));
    assertThat(statuses(stream, id)).containsExactly("pending", "processing", "ready");
    var message = stream.matching("relatorio", data -> true).getLast().data();
    assertThat(message.path("session_id").asString()).isEqualTo(session.id());
    assertThat(message.path("type").asString()).isEqualTo("general");
    assertThat(message.has("participation_id")).isFalse();

    // API-R-02: repetida e para trás são confirmadas sem efeito, sem nova mensagem no stream.
    complete(id, ready(id, session.id(), pdf, 3), receipt);
    complete(id, "{\"report_id\":\"%s\",\"status\":\"processing\"}".formatted(id), null);
    complete(id, "{\"report_id\":\"%s\",\"status\":\"failed\"}".formatted(id), null);
    await()
        .during(Duration.ofMillis(800))
        .atMost(Duration.ofSeconds(5))
        .untilAsserted(
            () -> {
              assertThat(BROKER.ready(COMPLETIONS)).isZero();
              assertThat(BROKER.ready(COMPLETIONS_DLQ)).isZero();
              assertThat(get(id, MonitoringApi.professorA()).path("status").asString())
                  .isEqualTo("ready");
              assertThat(statuses(stream, id)).hasSize(3);
            });

    var list = list(session.id(), MonitoringApi.professorA());
    assertThat(list.statusCode()).isEqualTo(200);
    assertThat(ApiHttpTest.json(list.body()).valueStream().map(r -> r.path("id").asString()))
        .containsExactly(id);
  }

  @Test
  @DisplayName(
      "CT-064, CT-085 e RPT-006 — coordenador pede geral e individual da sessão do professor A e"
          + " consulta; o solicitante é o coordenador")
  void coordinatorRequestsAndReadsReportsOfAnotherTeachersSession() throws Exception {
    var session = api.createSession(MonitoringApi.PRESET_NO_AI);
    api.start(session);
    var enrolled = api.enrollAndApprove(session);

    var individual =
        post(
            session.id(),
            "{\"type\":\"individual\",\"participation_id\":\"%s\"}"
                .formatted(enrolled.participationId()),
            coordinator());
    var general = post(session.id(), "{\"type\":\"general\"}", coordinator());

    assertThat(individual.statusCode()).as(individual.body()).isEqualTo(202);
    assertThat(general.statusCode()).as(general.body()).isEqualTo(202);
    var report = ApiHttpTest.json(individual.body());
    var id = report.path("id").asString();
    var coordinatorId = userId(TestUsers.COORDINATOR);
    assertThat(report.path("type").asString()).isEqualTo("individual");
    assertThat(report.path("participation_id").asString()).isEqualTo(enrolled.participationId());
    assertThat(report.path("requested_by").asString()).isEqualTo(coordinatorId);
    assertThat(
            jdbc.queryForObject(
                "SELECT solicitado_por_id FROM relatorios WHERE id = ?::uuid", UUID.class, id))
        .hasToString(coordinatorId);
    var body = ApiHttpTest.json(new String(takeRequest(id).getBody(), StandardCharsets.UTF_8));
    assertThat(body.path("type").asString()).isEqualTo("individual");
    assertThat(body.path("participation_id").asString()).isEqualTo(enrolled.participationId());
    assertThat(body.path("requested_by").asString()).isEqualTo(coordinatorId);

    // CT-085: a auditoria da T52 registra o coordenador como autor do pedido.
    await()
        .atMost(WAIT)
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForObject(
                            "SELECT usuario_id FROM auditoria WHERE id = ?::uuid"
                                + " AND acao = 'report.requested'",
                            UUID.class,
                            id))
                    .hasToString(coordinatorId));

    // RPT-006: o coordenador consulta e baixa; o professor dono também vê o pedido.
    assertThat(get(id, coordinator()).path("requested_by").asString()).isEqualTo(coordinatorId);
    assertThat(get(id, MonitoringApi.professorA()).path("id").asString()).isEqualTo(id);
    var pdf = pdf();
    var receipt = reserveReady(id, session.id(), pdf, 1);
    STORAGE.put(storageKey(session.id(), id), pdf);
    complete(id, ready(id, session.id(), pdf, 1), receipt);
    awaitStatus(id, "ready");
    assertThat(download(id, coordinator()).body()).isEqualTo(pdf);
    var list = ApiHttpTest.json(list(session.id(), coordinator()).body());
    assertThat(list.size()).isEqualTo(2);
    // Q-04: do pedido mais novo para o mais antigo.
    assertThat(list.get(0).path("id").asString())
        .isEqualTo(ApiHttpTest.json(general.body()).path("id").asString());
  }

  @Test
  @DisplayName("RPT-007 e CT-069 — professor de outra sessão recebe 403 em todas as rotas")
  void teacherOfAnotherSessionIsDenied() throws Exception {
    var session = api.createSession(MonitoringApi.PRESET_NO_AI);
    var id =
        ApiHttpTest.json(
                post(session.id(), "{\"type\":\"general\"}", MonitoringApi.professorA()).body())
            .path("id")
            .asString();

    assertThat(post(session.id(), "{\"type\":\"general\"}", professorB()).statusCode())
        .isEqualTo(403);
    assertThat(list(session.id(), professorB()).statusCode()).isEqualTo(403);
    assertThat(send("GET", "/api/v1/reports/" + id, professorB(), null).statusCode())
        .isEqualTo(403);
    assertThat(download(id, professorB()).statusCode()).isEqualTo(403);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM relatorios WHERE sessao_id = ?::uuid",
                Integer.class,
                session.id()))
        .isEqualTo(1);
  }

  @Test
  @DisplayName(
      "RPT-008 — failed sem recibo antes da reserva e com o recibo da reserva; download 409 e novo"
          + " pedido depois da falha")
  void failedReportShowsTheReasonAndCanBeRequestedAgain() throws Exception {
    var session = api.createSession(MonitoringApi.PRESET_NO_AI);
    var first = requestGeneral(session.id());
    var second = requestGeneral(session.id());
    var third = requestGeneral(session.id());

    // Sem a reserva: o Serviço de Relatórios recusou a mensagem antes de começar (P-02).
    complete(first, "{\"report_id\":\"%s\",\"status\":\"failed\"}".formatted(first), null);
    var withoutReason = awaitStatus(first, "failed");
    assertThat(withoutReason.path("error").asString())
        .isEqualTo("Não foi possível gerar o relatório.");
    assertThat(withoutReason.has("generated_at")).isFalse();

    // Com a reserva: processing e depois o failed da última entrega, com o recibo e o motivo.
    complete(second, "{\"report_id\":\"%s\",\"status\":\"processing\"}".formatted(second), null);
    assertThat(awaitStatus(second, "processing").path("processing_started_at").asString())
        .isNotBlank();
    var reason = "Modelo inválido.";
    var receipt = reserveFailed(second, reason);
    complete(
        second,
        "{\"report_id\":\"%s\",\"status\":\"failed\",\"error\":\"%s\"}".formatted(second, reason),
        receipt);
    var failed = awaitStatus(second, "failed");
    assertThat(failed.path("error").asString()).isEqualTo(reason);
    assertThat(failed.path("processing_started_at").asString()).isNotBlank();

    // Motivo maior que Relatorios.mensagem_erro é truncado em 500 caracteres (Q-09).
    var longReason = "Objeto ausente. " + "x".repeat(600);
    complete(
        third,
        "{\"report_id\":\"%s\",\"status\":\"failed\",\"error\":\"%s\"}"
            .formatted(third, longReason),
        null);
    assertThat(awaitStatus(third, "failed").path("error").asString())
        .isEqualTo(longReason.substring(0, 500));

    var notReady = download(second, MonitoringApi.professorA());
    assertThat(notReady.statusCode()).isEqualTo(409);
    assertThat(
            ApiHttpTest.json(new String(notReady.body(), StandardCharsets.UTF_8))
                .path("detail")
                .asString())
        .isEqualTo("O relatório não está pronto.");

    var again = post(session.id(), "{\"type\":\"general\"}", MonitoringApi.professorA());
    assertThat(again.statusCode()).isEqualTo(202);
    var retry = ApiHttpTest.json(again.body());
    assertThat(retry.path("id").asString()).isNotIn(first, second, third);
    assertThat(retry.path("status").asString()).isEqualTo("pending");
    takeRequest(retry.path("id").asString());
  }

  // ------------------------------------------------------------------------ validação do pedido

  @Test
  @DisplayName(
      "DER-011 e Q-03 — tipo e participação validados na borda; participação de outra sessão 422")
  void validatesTheRequest() throws Exception {
    var session = api.createSession(MonitoringApi.PRESET_NO_AI);
    api.start(session);
    var other = api.createSession(MonitoringApi.PRESET_NO_AI);
    api.start(other);
    var foreign = api.enrollAndApprove(other);
    var teacher = MonitoringApi.professorA();

    assertThat(errors(post(session.id(), "{}", teacher), 400))
        .containsExactly("type: não deve ser nulo");
    assertThat(errors(post(session.id(), "{\"type\":\"individual\"}", teacher), 400))
        .containsExactly("participation_id: é obrigatório no relatório individual");
    assertThat(
            errors(
                post(
                    session.id(),
                    "{\"type\":\"general\",\"participation_id\":\"%s\"}"
                        .formatted(foreign.participationId()),
                    teacher),
                400))
        .containsExactly("participation_id: não se aplica ao relatório geral");
    assertThat(
            errors(
                post(
                    session.id(),
                    "{\"type\":\"individual\",\"participation_id\":\"%s\"}"
                        .formatted(foreign.participationId()),
                    teacher),
                422))
        .containsExactly("participation_id: A participação não pertence à sessão.");
    assertThat(
            errors(
                post(
                    session.id(),
                    "{\"type\":\"individual\",\"participation_id\":\"%s\"}"
                        .formatted(UUID.randomUUID()),
                    teacher),
                422))
        .containsExactly("participation_id: A participação não pertence à sessão.");
    assertThat(post(UUID.randomUUID().toString(), "{\"type\":\"general\"}", coordinator()))
        .extracting(HttpResponse::statusCode)
        .isEqualTo(404);
    assertThat(send("GET", "/api/v1/reports/" + UUID.randomUUID(), coordinator(), null))
        .extracting(HttpResponse::statusCode)
        .isEqualTo(404);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM relatorios WHERE sessao_id = ?::uuid",
                Integer.class,
                session.id()))
        .isZero();
  }

  // -------------------------------------------------------- conclusões recusadas e DLQ (P-02)

  @Test
  @DisplayName(
      "P-02 e Q-08 — ready sem recibo, recibo errado, chave errada, relatório inexistente e JSON"
          + " ilegível vão para a DLQ sem mudar o estado")
  void rejectedCompletionsGoToTheDlq() throws Exception {
    var session = api.createSession(MonitoringApi.PRESET_NO_AI);
    var id = requestGeneral(session.id());
    var pdf = pdf();
    var receipt = reserveReady(id, session.id(), pdf, 2);
    var valid = ready(id, session.id(), pdf, 2);

    assertRejected(id, valid, null);
    assertRejected(id, valid, UUID.randomUUID().toString());
    assertRejected(
        id,
        valid.replace(storageKey(session.id(), id), storageKey(UUID.randomUUID().toString(), id)),
        receipt);
    assertRejected(id, valid.replace("\"pages\":2", "\"pages\":3"), receipt);
    // A finalização começou: o failed sem recibo não vale mais.
    assertRejected(id, "{\"report_id\":\"%s\",\"status\":\"failed\"}".formatted(id), null);
    var unknown = UUID.randomUUID().toString();
    assertRejected(
        unknown, "{\"report_id\":\"%s\",\"status\":\"processing\"}".formatted(unknown), null);
    assertRejected(id, "{\"report_id\":", null);
    assertRejected(id, "{\"report_id\":\"%s\",\"status\":\"done\"}".formatted(id), null);
    assertRejected(id, valid.replace("\"pages\":2", "\"pages\":0"), receipt);
    assertThat(get(id, MonitoringApi.professorA()).path("status").asString()).isEqualTo("pending");

    // O ready autorizado continua valendo depois das recusas.
    complete(id, valid, receipt);
    awaitStatus(id, "ready");
  }

  // ------------------------------------------------------------------------------ download (Q-06)

  @Test
  @DisplayName(
      "Q-06 — PDF ausente, adulterado ou acima do limite responde 500; MinIO parado responde 503"
          + " com Retry-After")
  void downloadChecksTheStoredFile() throws Exception {
    var session = api.createSession(MonitoringApi.PRESET_NO_AI);
    var id = requestGeneral(session.id());
    var pdf = pdf();
    var receipt = reserveReady(id, session.id(), pdf, 1);
    complete(id, ready(id, session.id(), pdf, 1), receipt);
    awaitStatus(id, "ready");
    var teacher = MonitoringApi.professorA();

    var missing = download(id, teacher);
    assertThat(missing.statusCode()).isEqualTo(500);
    assertThat(missing.headers().firstValue("Content-Type").orElse(""))
        .startsWith("application/problem+json");

    var tampered = pdf.clone();
    tampered[tampered.length - 2] = 'X';
    STORAGE.put(storageKey(session.id(), id), tampered);
    assertThat(download(id, teacher).statusCode()).isEqualTo(500);

    STORAGE.put(storageKey(session.id(), id), new byte[2048]);
    assertThat(download(id, teacher).statusCode()).isEqualTo(500);

    STORAGE.put(storageKey(session.id(), id), pdf);
    STORAGE.pause();
    try {
      var unavailable = download(id, teacher);
      assertThat(unavailable.statusCode()).isEqualTo(503);
      assertThat(unavailable.headers().firstValue("Retry-After")).hasValue("10");
    } finally {
      STORAGE.unpause();
    }
    assertThat(download(id, teacher).body()).isEqualTo(pdf);
  }

  // ---------------------------------------------------------------------------- NFR-16 (Q-15)

  @Test
  @DisplayName(
      "NFR-16 — com o broker fora, 20 pedidos respondem em menos de 1 s, a sessão continua"
          + " respondendo e os pedidos saem quando o broker volta")
  void requestsDoNotWaitForTheBroker() throws Exception {
    var session = api.createSession(MonitoringApi.PRESET_NO_AI);
    var ids = new HashSet<String>();
    BROKER.stopApp();
    try {
      for (var index = 0; index < 20; index++) {
        var started = System.nanoTime();
        var response = post(session.id(), "{\"type\":\"general\"}", MonitoringApi.professorA());
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(1));
        assertThat(response.statusCode()).isEqualTo(202);
        ids.add(ApiHttpTest.json(response.body()).path("id").asString());
      }
      var started = System.nanoTime();
      var sessionResponse =
          send("GET", "/api/v1/sessions/" + session.id(), MonitoringApi.professorA(), null);
      assertThat(sessionResponse.statusCode()).isEqualTo(200);
      assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(1));
    } finally {
      BROKER.startApp();
    }

    // Q-13: o reenvio das publicações incompletas entrega todos os pedidos.
    var delivered = new HashSet<String>();
    await()
        .atMost(Duration.ofSeconds(60))
        .pollInterval(Duration.ofMillis(500))
        .untilAsserted(
            () -> {
              delivered.addAll(drain(REQUESTS));
              assertThat(delivered).containsAll(ids);
            });
  }

  // ------------------------------------------------------------------------------------ apoio

  private String requestGeneral(String sessionId) throws Exception {
    var response = post(sessionId, "{\"type\":\"general\"}", MonitoringApi.professorA());
    assertThat(response.statusCode()).as(response.body()).isEqualTo(202);
    var id = ApiHttpTest.json(response.body()).path("id").asString();
    takeRequest(id);
    return id;
  }

  private Message takeRequest(String id) {
    var found = new Message[1];
    await()
        .atMost(WAIT)
        .until(
            () -> {
              found[0] = BROKER.take(REQUESTS, id);
              return found[0] != null;
            });
    return found[0];
  }

  private Set<String> drain(String queue) {
    var ids = new HashSet<String>();
    var template = BROKER.admin();
    for (var message = template.receive(queue);
        message != null;
        message = template.receive(queue)) {
      ids.add(message.getMessageProperties().getMessageId());
    }
    return ids;
  }

  /** Publica a conclusão como o Serviço de Relatórios, com o recibo no header (P-02). */
  private void complete(String reportId, String json, String receipt) {
    complete(reportId, json, receipt, UUID.randomUUID().toString());
  }

  private void complete(String reportId, String json, String receipt, String messageId) {
    var properties = new MessageProperties();
    properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
    properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
    properties.setMessageId(messageId);
    properties.setCorrelationId(reportId);
    if (receipt != null) {
      properties.setHeader("receipt", receipt);
    }
    BROKER
        .admin()
        .send(
            "argos.relatorios",
            COMPLETIONS,
            new Message(json.getBytes(StandardCharsets.UTF_8), properties));
  }

  private void assertRejected(String reportId, String json, String receipt) {
    var messageId = UUID.randomUUID().toString();
    complete(reportId, json, receipt, messageId);
    await()
        .atMost(WAIT)
        .untilAsserted(() -> assertThat(BROKER.take(COMPLETIONS_DLQ, messageId)).isNotNull());
  }

  private JsonNode awaitStatus(String id, String status) {
    var found = new JsonNode[1];
    await()
        .atMost(WAIT)
        .untilAsserted(
            () -> {
              found[0] = get(id, MonitoringApi.professorA());
              assertThat(found[0].path("status").asString()).isEqualTo(status);
            });
    return found[0];
  }

  /** Reserva, finalização e conclusão {@code ready} pelas rotas internas reais (V5). */
  private String reserveReady(String reportId, String sessionId, byte[] pdf, int pages)
      throws Exception {
    var lease = acquire(reportId);
    var file =
        """
        {"storage_key":"%s","sha256":"%s","size":%d,"pages":%d}
        """
            .formatted(storageKey(sessionId, reportId), sha256(pdf), pdf.length, pages);
    var finalization =
        internal(
            reportId,
            "/finalization",
            """
            {"lease":%s,"temporary_key":"tmp/%s.pdf","temporary_version":"staged-v1","pdf":%s}
            """
                .formatted(proof(lease), reportId, file));
    var completion =
        internal(
            reportId,
            "/ready",
            """
            {"lease":%s,"finalization_id":%s,"definitive_version":"stored-v1","pdf":%s}
            """
                .formatted(proof(lease), finalization.path("finalization_id"), file));
    return completion.path("receipt").asString();
  }

  /** Reserva e conclusão {@code failed} da última entrega pelas rotas internas reais (V5). */
  private String reserveFailed(String reportId, String reason) throws Exception {
    var lease = acquire(reportId);
    var completion =
        internal(
            reportId,
            "/failed",
            """
            {"lease":%s,"delivery_count":2,"error":"%s"}
            """
                .formatted(proof(lease), reason));
    return completion.path("receipt").asString();
  }

  private JsonNode acquire(String reportId) throws Exception {
    return internal(reportId, "/acquire", "{\"attempt_id\":\"%s\"}".formatted(UUID.randomUUID()))
        .path("lease");
  }

  private JsonNode internal(String reportId, String operation, String body) throws Exception {
    var request =
        HttpRequest.newBuilder(
                URI.create(
                    "http://127.0.0.1:"
                        + port
                        + "/api/v1/internal/reports/"
                        + reportId
                        + "/generation-reservation"
                        + operation))
            .timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/json")
            .header("X-API-Key", KEY)
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
    var response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    assertThat(response.statusCode()).as(operation + " " + response.body()).isEqualTo(200);
    return ApiHttpTest.json(response.body());
  }

  private static String proof(JsonNode lease) {
    return "{\"token\":%s,\"version\":%s}".formatted(lease.path("token"), lease.path("version"));
  }

  private static String ready(String reportId, String sessionId, byte[] pdf, int pages) {
    return """
        {"report_id":"%s","status":"ready","storage_key":"%s","sha256":"%s","pages":%d,\
        "campo_novo":"ignorado"}
        """
        .formatted(reportId, storageKey(sessionId, reportId), sha256(pdf), pages);
  }

  private static String storageKey(String sessionId, String reportId) {
    return "relatorios/" + sessionId + "/" + reportId + ".pdf";
  }

  /** PDF sintético, diferente a cada chamada. */
  private static byte[] pdf() {
    return ("%PDF-1.4\n% relatorio sintetico " + UUID.randomUUID() + "\n%%EOF\n")
        .getBytes(StandardCharsets.US_ASCII);
  }

  private static String sha256(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible);
    }
  }

  private String userId(String subject) {
    return jdbc.queryForObject(
            "SELECT id FROM usuarios WHERE identity_subject = ?", UUID.class, subject)
        .toString();
  }

  private SseStream stream(String sessionId, String token) throws Exception {
    var stream = SseStream.open(port, sessionId, token);
    streams.add(stream);
    assertThat(stream.statusCode()).isEqualTo(200);
    return stream;
  }

  private static List<String> statuses(SseStream stream, String reportId) {
    return stream
        .matching("relatorio", data -> reportId.equals(data.path("report_id").asString()))
        .stream()
        .map(message -> message.data().path("status").asString())
        .toList();
  }

  private static List<String> errors(HttpResponse<String> response, int status) {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
    return ApiHttpTest.json(response.body())
        .path("errors")
        .valueStream()
        .map(error -> error.path("field").asString() + ": " + error.path("message").asString())
        .toList();
  }

  private HttpResponse<String> post(String sessionId, String body, String token) throws Exception {
    return send("POST", "/api/v1/sessions/" + sessionId + "/reports", token, body);
  }

  private HttpResponse<String> list(String sessionId, String token) throws Exception {
    return send("GET", "/api/v1/sessions/" + sessionId + "/reports", token, null);
  }

  private JsonNode get(String id, String token) throws Exception {
    var response = send("GET", "/api/v1/reports/" + id, token, null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    return ApiHttpTest.json(response.body());
  }

  private HttpResponse<byte[]> download(String id, String token) throws Exception {
    var request =
        HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/v1/reports/" + id + "/download"))
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", "Bearer " + token)
            .header("Accept", "application/pdf")
            .GET()
            .build();
    return CLIENT.send(request, HttpResponse.BodyHandlers.ofByteArray());
  }

  private HttpResponse<String> send(String method, String path, String token, String body)
      throws Exception {
    return api.send(method, path, token, body);
  }

  private static String professorB() {
    return MonitoringApi.token(
        TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, "Professor B", "professor");
  }

  private static String coordinator() {
    return MonitoringApi.token(
        TestUsers.COORDINATOR, TestUsers.COORDINATOR_REGISTRATION, "Coordenador", "coordenador");
  }
}
