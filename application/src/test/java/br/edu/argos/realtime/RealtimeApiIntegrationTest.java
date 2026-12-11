package br.edu.argos.realtime;

import static br.edu.argos.support.MonitoringApi.PRESET_NO_AI;
import static br.edu.argos.support.MonitoringApi.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.MonitoringApi;
import br.edu.argos.support.MonitoringApi.Enrolled;
import br.edu.argos.support.MonitoringApi.Session;
import br.edu.argos.support.SimulatedClient;
import br.edu.argos.support.SimulatedClient.Draft;
import br.edu.argos.support.SseStream;
import br.edu.argos.support.TestBroker;
import br.edu.argos.support.TestDatabase;
import br.edu.argos.support.TestUsers;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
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
import tools.jackson.databind.JsonNode;

/**
 * Stream SSE da sessão, consulta de eventos e marcação de alerta como analisado (SPEC-018), de
 * ponta a ponta com PostgreSQL e RabbitMQ reais e o stream consumido por HTTP real, como a
 * dashboard com {@code fetch} (API-R-01). O teste faz o papel do cliente com o {@link
 * SimulatedClient}. Dados sintéticos; o keep-alive e a detecção de presença são mais rápidos que os
 * padrões, para o teste não demorar.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class RealtimeApiIntegrationTest {

  @Container static final TestDatabase POSTGRES = new TestDatabase();

  @Container static final TestBroker BROKER = new TestBroker();

  private static final Duration KEEP_ALIVE = Duration.ofSeconds(1);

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
    registry.add("argos.monitoring.retry-delays", () -> "500ms,1000ms");
    registry.add("argos.sessions.deadline-check-interval", () -> "PT1H");
    registry.add("argos.participation.presence-initial-delay", () -> "PT1S");
    registry.add("argos.participation.presence-check-interval", () -> "PT0.5S");
    registry.add("argos.realtime.keep-alive", KEEP_ALIVE::toString);
  }

  @BeforeEach
  void setUp() {
    api = new MonitoringApi(port);
  }

  @AfterEach
  void closeStreams() {
    streams.forEach(SseStream::close);
  }

  // ------------------------------------------------------------------ acesso ao stream (CT-111)

  @Test
  @DisplayName("CT-111 e CA-02 — acesso ao stream: 401, 403, 404, token na URL e coordenador")
  void ct111AcessoAoStream() throws Exception {
    var session = api.createSession(PRESET_NO_AI);

    var noToken = open(session, null);
    assertThat(noToken.statusCode()).isEqualTo(401);

    var professorB = open(session, professorB());
    assertThat(professorB.statusCode()).isEqualTo(403);
    assertThat(professorB.header("Content-Type")).startsWith("application/problem+json");

    var missing = SseStream.open(port, UUID.randomUUID().toString(), MonitoringApi.professorA());
    streams.add(missing);
    assertThat(missing.statusCode()).isEqualTo(404);
    assertThat(missing.header("Content-Type")).startsWith("application/problem+json");

    // API-R-01: o token na URL não autentica.
    var inUrl =
        SseStream.open(
            URI.create(
                "http://127.0.0.1:"
                    + port
                    + "/api/v1/sessions/"
                    + session.id()
                    + "/stream?access_token="
                    + MonitoringApi.professorA()),
            null);
    streams.add(inUrl);
    assertThat(inUrl.statusCode()).isEqualTo(401);

    var coordinator = open(session, coordinator());
    assertThat(coordinator.statusCode()).isEqualTo(200);
    assertThat(coordinator.header("Content-Type")).startsWith("text/event-stream");
    assertThat(coordinator.header("Cache-Control")).contains("no-cache");
    assertThat(coordinator.header("X-Accel-Buffering")).isEqualTo("no");
    // Comentário inicial e keep-alive (Q-03, issue #18).
    await()
        .atMost(KEEP_ALIVE.multipliedBy(5))
        .until(
            () ->
                coordinator.comments().contains(": connected")
                    && coordinator.comments().contains(": keep-alive"));
    assertThat(coordinator.comments().getFirst()).isEqualTo(": connected");
  }

  // ------------------------------------------------------------- participantes (CT-059)

  @Test
  @DisplayName(
      "CT-059 — pedido, recusa, aprovação, início, desconexão, volta e saída pelo stream e na"
          + " consulta")
  void ct059EstadoDasParticipacoes() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var owner = open(session, MonitoringApi.professorA());
    assertThat(owner.statusCode()).isEqualTo(200);

    var enrolled = api.enroll(session);
    var requested = owner.await("participante", data -> isKind(data, enrolled, "requested")).data();
    assertThat(requested.path("status").asString()).isEqualTo("pending");
    assertThat(requested.path("connection_id").asString()).isEqualTo(enrolled.connectionId());
    assertThat(requested.path("participant").path("registration").asString())
        .isEqualTo(enrolled.participant().registration());
    assertThat(requested.path("participant").path("name").asString())
        .isEqualTo(enrolled.participant().name());
    assertThat(participation(session, enrolled).path("status").asString()).isEqualTo("pending");

    api.reject(enrolled);
    assertThat(
            owner
                .await("participante", data -> isKind(data, enrolled, "rejected"))
                .data()
                .path("status")
                .asString())
        .isEqualTo("rejected");

    var again = api.enroll(session, enrolled.participant());
    assertThat(owner.matching("participante", data -> isKind(data, again, "requested")))
        .isNotEmpty();
    approve(again);
    assertThat(
            owner
                .await("participante", data -> isKind(data, again, "approved"))
                .data()
                .path("status")
                .asString())
        .isEqualTo("approved");

    api.start(session);
    var started = owner.await("sessao", data -> "started".equals(data.path("kind").asString()));
    assertThat(started.data().path("status").asString()).isEqualTo("in_progress");
    assertThat(connectionStatus(session, again)).isEqualTo("online");

    // Sem heartbeat por 15 s, desconectado (RNF-31); a participação continua aprovada.
    var disconnected =
        owner.await(
            "participante", data -> isKind(data, again, "disconnected"), Duration.ofSeconds(25));
    assertThat(disconnected.data().path("status").asString()).isEqualTo("approved");
    assertThat(connectionStatus(session, again)).isEqualTo("offline");
    owner.await(
        "alerta",
        data ->
            "participant_disconnected".equals(data.path("type").asString())
                && again.connectionId().equals(data.path("connection_id").asString()));

    assertThat(api.heartbeat(again, 0, true).statusCode()).isEqualTo(200);
    assertThat(
            owner
                .await("participante", data -> isKind(data, again, "connected"))
                .data()
                .path("status")
                .asString())
        .isEqualTo("approved");
    assertThat(connectionStatus(session, again)).isEqualTo("online");

    var leave =
        api.send(
            "POST",
            "/api/v1/participations/" + again.participationId() + "/leave",
            again.participant().token(),
            null);
    assertThat(leave.statusCode()).as(leave.body()).isEqualTo(200);
    assertThat(
            owner
                .await("participante", data -> isKind(data, again, "left"))
                .data()
                .path("status")
                .asString())
        .isEqualTo("ended");
    assertThat(participation(session, again).path("status").asString()).isEqualTo("ended");
    owner.await(
        "evento",
        data ->
            "participant_left".equals(data.path("type").asString())
                && "server".equals(data.path("origin").asString()));
  }

  @Test
  void retiradaChegaAoStreamEHeartbeatInterrompeMonitoramento() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var enrolled = api.enrollAndApprove(session);
    api.start(session);
    var owner = open(session, MonitoringApi.professorA());
    var response =
        api.send(
            "POST",
            "/api/v1/participations/" + enrolled.participationId() + "/remove",
            MonitoringApi.professorA(),
            null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    var change = owner.await("participante", data -> isKind(data, enrolled, "removed")).data();
    assertThat(change.path("status").asString()).isEqualTo("ended");
    var event =
        owner
            .await(
                "evento",
                data ->
                    "participant_removed".equals(data.path("type").asString())
                        && enrolled.connectionId().equals(data.path("connection_id").asString()))
            .data();
    assertThat(event.path("classification").asString()).isEqualTo("record");
    assertThat(event.path("origin").asString()).isEqualTo("server");
    assertThat(event.path("data").path("removed_by").asString()).isNotBlank();
    var heartbeat = api.heartbeat(enrolled, 0, false);
    assertThat(heartbeat.statusCode()).as(heartbeat.body()).isEqualTo(200);
    var ended = MonitoringApi.json(heartbeat);
    assertThat(ended.path("participation_status").asString()).isEqualTo("ended");
    assertThat(ended.hasNonNull("hmac_key")).isFalse();
    assertThat(ended.hasNonNull("proof_token")).isFalse();
    var again = api.enroll(session, enrolled.participant());
    assertThat(again.participationId()).isEqualTo(enrolled.participationId());
    assertThat(
            owner
                .await("participante", data -> isKind(data, again, "requested"))
                .data()
                .path("status")
                .asString())
        .isEqualTo("pending");
  }

  // ------------------------------------------------------------- alertas e registros (CT-060)

  @Test
  @DisplayName("CT-060 — alerta, registro e divergência chegam separados, com o Event completo")
  void ct060AlertaERegistro() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var enrolled = api.enrollAndApprove(session);
    api.start(session);
    var owner = open(session, MonitoringApi.professorA());
    var client = api.client(enrolled);

    var alert =
        client.signed(
            1,
            Draft.alert("process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe")));
    var record = client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova")));
    // O cliente classificou como registro, mas a API encontra o ChatGPT (RF-39, 015-P-06).
    var divergent =
        client.signed(3, Draft.record("process_started", Map.of("name", "ChatGPT.exe")));
    assertThat(api.events(enrolled, SimulatedClient.batch(alert, record, divergent)).statusCode())
        .isEqualTo(202);

    var alertMessage = owner.await("alerta", data -> hasId(data, alert)).data();
    assertThat(alertMessage.path("classification").asString()).isEqualTo("alert");
    assertThat(alertMessage.path("origin").asString()).isEqualTo("client");
    assertThat(alertMessage.path("sequence").asLong()).isEqualTo(1);
    assertThat(alertMessage.path("blacklist_item").asString()).isEqualTo("ChatGPT (aplicativo)");
    assertThat(alertMessage.path("participation_id").asString())
        .isEqualTo(enrolled.participationId());
    assertThat(alertMessage.path("data").path("name").asString()).isEqualTo("ChatGPT.exe");
    assertThat(alertMessage.has("hmac")).isFalse();
    assertThat(alertMessage.has("reviewed_at")).isFalse();

    var recordMessage = owner.await("evento", data -> hasId(data, record)).data();
    assertThat(recordMessage.path("classification").asString()).isEqualTo("record");
    assertThat(recordMessage.path("classification_divergence").asBoolean()).isFalse();

    var divergentMessage = owner.await("alerta", data -> hasId(data, divergent)).data();
    assertThat(divergentMessage.path("classification").asString()).isEqualTo("record");
    assertThat(divergentMessage.path("classification_divergence").asBoolean()).isTrue();

    assertThat(owner.matching("evento", data -> hasId(data, alert))).isEmpty();
    assertThat(owner.matching("alerta", data -> hasId(data, record))).isEmpty();
  }

  // ------------------------------------------------------------- marcar alerta (CT-062)

  @Test
  @DisplayName(
      "CT-062 — o dono marca alerta do cliente e do servidor; sai dos pendentes; repetição e"
          + " registro")
  void ct062MarcarAlertaComoAnalisado() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var enrolled = api.enroll(session, "outro.usuario");
    approve(enrolled);
    api.start(session);
    var owner = open(session, MonitoringApi.professorA());
    var client = api.client(enrolled);
    var alert =
        client.signed(
            1,
            Draft.alert("process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe")));
    var record = client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova")));
    assertThat(api.events(enrolled, SimulatedClient.batch(alert, record)).statusCode())
        .isEqualTo(202);
    owner.await("evento", data -> hasId(data, record));
    var alertId = (String) alert.get("id");

    assertThat(ids(events(session, "?reviewed=false"))).contains(alertId);

    var reviewed = api.send("POST", reviewedPath(alertId), MonitoringApi.professorA(), null);
    assertThat(reviewed.statusCode()).as(reviewed.body()).isEqualTo(200);
    var body = json(reviewed);
    var professorAId = professorAId();
    assertThat(body.path("id").asString()).isEqualTo(alertId);
    assertThat(body.path("reviewed_by").asString()).isEqualTo(professorAId.toString());
    assertThat(body.path("reviewed_at").asString()).isNotEmpty();
    var row =
        jdbc.queryForMap(
            "SELECT analisado_em, analisado_por_id FROM eventos WHERE id = ?",
            UUID.fromString(alertId));
    assertThat(row.get("analisado_por_id")).isEqualTo(professorAId);
    assertThat(row.get("analisado_em")).isNotNull();

    var update =
        owner.await("alerta", data -> hasId(data, alert) && data.hasNonNull("reviewed_at")).data();
    assertThat(update.path("reviewed_by").asString()).isEqualTo(professorAId.toString());
    assertThat(update.path("reviewed_at").asString())
        .isEqualTo(body.path("reviewed_at").asString());

    // Sai dos pendentes (CT-062).
    assertThat(ids(events(session, "?reviewed=false"))).doesNotContain(alertId);
    assertThat(ids(events(session, "?reviewed=true"))).containsExactly(alertId);

    // Repetição: a marcação original, sem nova mensagem (Q-04).
    var repeated = api.send("POST", reviewedPath(alertId), MonitoringApi.professorA(), null);
    assertThat(repeated.statusCode()).isEqualTo(200);
    assertThat(json(repeated).path("reviewed_at").asString())
        .isEqualTo(body.path("reviewed_at").asString());
    Thread.sleep(1_000);
    assertThat(
            owner.matching("alerta", data -> hasId(data, alert) && data.hasNonNull("reviewed_at")))
        .hasSize(1);

    // Registro: 422 e nada muda (Q-04, Q-11).
    var recordId = (String) record.get("id");
    var notAlert = api.send("POST", reviewedPath(recordId), MonitoringApi.professorA(), null);
    assertThat(notAlert.statusCode()).isEqualTo(422);
    assertThat(notAlert.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    assertThat(json(notAlert).path("detail").asString()).isEqualTo("O evento não é um alerta.");
    assertThat(
            jdbc.queryForObject(
                "SELECT analisado_em IS NULL FROM eventos WHERE id = ?",
                Boolean.class,
                UUID.fromString(recordId)))
        .isTrue();

    // Alerta do servidor também é marcado (CT-062, PD-01).
    var mismatch =
        jdbc.queryForObject(
            "SELECT id FROM eventos WHERE conexao_id = ? AND tipo_evento = 'windows_user_mismatch'",
            UUID.class,
            UUID.fromString(enrolled.connectionId()));
    var serverReview =
        api.send("POST", reviewedPath(mismatch.toString()), MonitoringApi.professorA(), null);
    assertThat(serverReview.statusCode()).as(serverReview.body()).isEqualTo(200);
    assertThat(json(serverReview).path("origin").asString()).isEqualTo("server");
    assertThat(json(serverReview).path("reviewed_by").asString())
        .isEqualTo(professorAId.toString());

    var missing =
        api.send(
            "POST", reviewedPath(UUID.randomUUID().toString()), MonitoringApi.professorA(), null);
    assertThat(missing.statusCode()).isEqualTo(404);
  }

  // ------------------------------------------------------------- coordenador (CT-093, CT-111)

  @Test
  @DisplayName("CT-093 — coordenador e professor B não marcam alerta da sessão do professor A")
  void ct093CoordenadorNaoMarcaAlerta() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var enrolled = api.enrollAndApprove(session);
    api.start(session);
    var owner = open(session, MonitoringApi.professorA());
    var client = api.client(enrolled);
    var alert =
        client.signed(
            1,
            Draft.alert("process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe")));
    assertThat(api.events(enrolled, SimulatedClient.batch(alert)).statusCode()).isEqualTo(202);
    owner.await("alerta", data -> hasId(data, alert));
    var alertId = (String) alert.get("id");

    for (var token : List.of(coordinator(), professorB())) {
      var response = api.send("POST", reviewedPath(alertId), token, null);
      assertThat(response.statusCode()).isEqualTo(403);
      assertThat(response.headers().firstValue("Content-Type"))
          .hasValue("application/problem+json");
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT analisado_em IS NULL AND analisado_por_id IS NULL FROM eventos WHERE id = ?",
                Boolean.class,
                UUID.fromString(alertId)))
        .isTrue();
    Thread.sleep(1_000);
    assertThat(owner.matching("alerta", data -> hasId(data, alert))).hasSize(1);
    assertThat(ids(events(session, "?reviewed=false"))).contains(alertId);
  }

  @Test
  @DisplayName("CT-111 — coordenador acompanha a sessão em andamento do professor A, sem conduzir")
  void ct111CoordenadorAcompanha() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var enrolled = api.enrollAndApprove(session);
    api.start(session);
    var coordinator = open(session, coordinator());
    var owner = open(session, MonitoringApi.professorA());
    assertThat(coordinator.statusCode()).isEqualTo(200);

    var late = api.enroll(session);
    coordinator.await("participante", data -> isKind(data, late, "requested"));
    owner.await("participante", data -> isKind(data, late, "requested"));

    var client = api.client(enrolled);
    var alert =
        client.signed(
            1,
            Draft.alert("process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe")));
    var record = client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova")));
    assertThat(api.events(enrolled, SimulatedClient.batch(alert, record)).statusCode())
        .isEqualTo(202);
    var seen = coordinator.await("alerta", data -> hasId(data, alert)).data();
    coordinator.await("evento", data -> hasId(data, record));
    assertThat(seen).isEqualTo(owner.await("alerta", data -> hasId(data, alert)).data());

    // A consulta também vale para o coordenador (RF-49).
    assertThat(ids(eventsAs(session, "?classification=alert", coordinator())))
        .contains((String) alert.get("id"));

    // Sem ações de condução (CT-092, CT-093).
    var approve =
        api.send(
            "POST",
            "/api/v1/participations/" + late.participationId() + "/approve",
            coordinator(),
            null);
    assertThat(approve.statusCode()).isEqualTo(403);
    assertThat(
            api.send("POST", reviewedPath((String) alert.get("id")), coordinator(), null)
                .statusCode())
        .isEqualTo(403);
  }

  // ------------------------------------------------------------- sessão (CA-06) e isolamento

  @Test
  @DisplayName(
      "CA-06 e CA-14 — horário-limite, código e encerramento; outra sessão não recebe nada")
  void sessaoEIsolamento() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var other = api.createSession(PRESET_NO_AI);
    api.start(session);
    var owner = open(session, MonitoringApi.professorA());
    var otherStream = open(other, MonitoringApi.professorA());

    var deadline = Instant.now().plus(Duration.ofHours(1)).truncatedTo(ChronoUnit.SECONDS);
    var changed =
        api.send(
            "PATCH",
            "/api/v1/sessions/" + session.id() + "/deadline",
            MonitoringApi.professorA(),
            "{\"deadline\":\"" + deadline + "\"}");
    assertThat(changed.statusCode()).as(changed.body()).isEqualTo(200);
    var deadlineMessage =
        owner
            .await("sessao", data -> "deadline_changed".equals(data.path("kind").asString()))
            .data();
    assertThat(Instant.parse(deadlineMessage.path("deadline").asString())).isEqualTo(deadline);
    assertThat(deadlineMessage.path("status").asString()).isEqualTo("in_progress");
    assertThat(deadlineMessage.path("session_id").asString()).isEqualTo(session.id());

    var code =
        api.send(
            "POST", "/api/v1/sessions/" + session.id() + "/code", MonitoringApi.professorA(), null);
    assertThat(code.statusCode()).isEqualTo(200);
    var codeMessage =
        owner.await("sessao", data -> "code_changed".equals(data.path("kind").asString())).data();
    var newCode = json(code).path("code").asString();
    assertThat(codeMessage.toString()).doesNotContain(newCode);
    assertThat(codeMessage.has("code")).isFalse();

    api.end(session);
    var ended = owner.await("sessao", data -> "ended".equals(data.path("kind").asString())).data();
    assertThat(ended.path("status").asString()).isEqualTo("finished");

    // O stream continua aberto depois do fim (Q-03).
    var commentsBefore = owner.comments().size();
    await()
        .atMost(KEEP_ALIVE.multipliedBy(5))
        .until(() -> owner.comments().size() > commentsBefore);
    assertThat(owner.ended()).isFalse();

    assertThat(otherStream.messages()).isEmpty();
  }

  // ------------------------------------------------------------- fim do stream (P-03)

  @Test
  @DisplayName("P-03 e CA-15 — o stream termina no exp do token")
  void streamTerminaNoExpDoToken() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var expiresAt = Instant.now().plus(Duration.ofSeconds(3));
    var shortToken =
        FakeIssuer.shared()
            .accessToken(
                claims ->
                    claims
                        .subject(TestUsers.PROFESSOR_A)
                        .claim("matricula", TestUsers.PROFESSOR_A_REGISTRATION)
                        .claim("name", "Professor A")
                        .claim(
                            "realm_access",
                            Map.of("roles", List.of("professor", FakeIssuer.DEFAULT_ROLES)))
                        .expirationTime(Date.from(expiresAt)));
    var stream = open(session, shortToken);
    assertThat(stream.statusCode()).isEqualTo(200);
    await().atMost(Duration.ofSeconds(10)).until(stream::ended);
    assertThat(Instant.now()).isAfterOrEqualTo(expiresAt.minusMillis(200));
  }

  // ------------------------------------------------------------- consulta (Q-07)

  @Test
  @DisplayName("Q-07 — filtros, ordem, paginação e erros da consulta de eventos")
  void consultaDeEventos() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var enrolled = api.enrollAndApprove(session);
    var other = api.createSession(PRESET_NO_AI);
    var otherEnrolled = api.enrollAndApprove(other);
    api.start(session);
    var owner = open(session, MonitoringApi.professorA());
    var client = api.client(enrolled);
    var first = client.signed(1, Draft.record("monitoring_started", Map.of()));
    var alert =
        client.signed(
            2,
            Draft.alert("process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe")));
    var last = client.signed(3, Draft.record("window_focus_changed", Map.of("title", "Prova")));
    assertThat(api.events(enrolled, SimulatedClient.batch(first, alert, last)).statusCode())
        .isEqualTo(202);
    owner.await("evento", data -> hasId(data, last));

    var all = events(session, "");
    var clientIds =
        ids(all).stream()
            .filter(id -> List.of(first.get("id"), alert.get("id"), last.get("id")).contains(id))
            .toList();
    assertThat(clientIds)
        .containsExactly(
            (String) first.get("id"), (String) alert.get("id"), (String) last.get("id"));
    assertThat(all.path("total_items").asLong()).isEqualTo(all.path("items").size());

    assertThat(ids(events(session, "?classification=alert")))
        .contains((String) alert.get("id"))
        .doesNotContain((String) first.get("id"));
    assertThat(ids(events(session, "?classification=record")))
        .contains((String) first.get("id"))
        .doesNotContain((String) alert.get("id"));
    assertThat(ids(events(session, "?participation_id=" + enrolled.participationId())))
        .contains((String) alert.get("id"));
    assertThat(
            events(session, "?participation_id=" + otherEnrolled.participationId()).path("items"))
        .isEmpty();

    var page = events(session, "?size=1&page=1");
    assertThat(page.path("items")).hasSize(1);
    assertThat(page.path("size").asInt()).isEqualTo(1);
    assertThat(page.path("page").asInt()).isEqualTo(1);
    assertThat(page.path("total_pages").asLong()).isEqualTo(all.path("total_items").asLong());
    assertThat(page.path("items").get(0).path("id").asString())
        .isEqualTo(all.path("items").get(1).path("id").asString());

    assertThat(
            api.send(
                    "GET",
                    "/api/v1/sessions/" + session.id() + "/events?size=0",
                    MonitoringApi.professorA(),
                    null)
                .statusCode())
        .isEqualTo(400);
    assertThat(
            api.send(
                    "GET",
                    "/api/v1/sessions/" + UUID.randomUUID() + "/events",
                    MonitoringApi.professorA(),
                    null)
                .statusCode())
        .isEqualTo(404);
    assertThat(
            api.send("GET", "/api/v1/sessions/" + session.id() + "/events", professorB(), null)
                .statusCode())
        .isEqualTo(403);
  }

  // ------------------------------------------------------------- latência (NFR-09)

  @Test
  @DisplayName("NFR-09 — 50 participantes: p95 do 202 do lote à mensagem alerta até 2 s")
  void nfr09LatenciaComCinquentaParticipantes() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var enrolled = new ArrayList<Enrolled>();
    for (var i = 0; i < 50; i++) {
      enrolled.add(api.enrollAndApprove(session));
    }
    api.start(session);
    var clients = new ArrayList<SimulatedClient>();
    for (var participant : enrolled) {
      clients.add(api.client(participant));
    }
    var owner = open(session, MonitoringApi.professorA());
    await().atMost(Duration.ofSeconds(5)).until(() -> owner.comments().contains(": connected"));

    var accepted = new ConcurrentHashMap<String, Long>();
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      for (var i = 0; i < enrolled.size(); i++) {
        var participant = enrolled.get(i);
        var client = clients.get(i);
        executor.submit(
            () -> {
              var alert =
                  client.signed(
                      1,
                      Draft.alert(
                          "process_started",
                          "ChatGPT (aplicativo)",
                          Map.of("name", "ChatGPT.exe")));
              var response = api.events(participant, SimulatedClient.batch(alert));
              assertThat(response.statusCode()).isEqualTo(202);
              accepted.put((String) alert.get("id"), System.nanoTime());
              return null;
            });
      }
    }
    assertThat(accepted).hasSize(50);
    await()
        .atMost(Duration.ofSeconds(30))
        .until(
            () ->
                owner
                        .matching(
                            "alerta", data -> accepted.containsKey(data.path("id").asString()))
                        .size()
                    == 50);

    var latencies =
        owner.matching("alerta", data -> accepted.containsKey(data.path("id").asString())).stream()
            .map(
                message ->
                    Math.max(
                        0,
                        (message.receivedAtNanos()
                                - accepted.get(message.data().path("id").asString()))
                            / 1_000_000))
            .sorted()
            .toList();
    var p50 = latencies.get(latencies.size() / 2 - 1);
    var p95 = latencies.get((int) Math.ceil(latencies.size() * 0.95) - 1);
    var max = latencies.getLast();
    System.out.printf("NFR-09: 50 alertas, p50=%d ms, p95=%d ms, máximo=%d ms%n", p50, p95, max);
    assertThat(p95).isLessThanOrEqualTo(2_000L);
  }

  // ------------------------------------------------------------- apoio

  private SseStream open(Session session, String token) throws Exception {
    var stream = SseStream.open(port, session.id(), token);
    streams.add(stream);
    return stream;
  }

  private void approve(Enrolled enrolled) throws Exception {
    var response =
        api.send(
            "POST",
            "/api/v1/participations/" + enrolled.participationId() + "/approve",
            MonitoringApi.professorA(),
            null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
  }

  private JsonNode participation(Session session, Enrolled enrolled) throws Exception {
    var response =
        api.send(
            "GET",
            "/api/v1/sessions/" + session.id() + "/participations",
            MonitoringApi.professorA(),
            null);
    assertThat(response.statusCode()).isEqualTo(200);
    for (var item : json(response)) {
      if (item.path("id").asString().equals(enrolled.participationId())) {
        return item;
      }
    }
    throw new AssertionError("Participação ausente: " + enrolled.participationId());
  }

  private String connectionStatus(Session session, Enrolled enrolled) throws Exception {
    for (var connection : participation(session, enrolled).path("connections")) {
      if (connection.path("id").asString().equals(enrolled.connectionId())) {
        return connection.path("status").asString();
      }
    }
    throw new AssertionError("Conexão ausente: " + enrolled.connectionId());
  }

  private JsonNode events(Session session, String query) throws Exception {
    return eventsAs(session, query, MonitoringApi.professorA());
  }

  private JsonNode eventsAs(Session session, String query, String token) throws Exception {
    var response =
        api.send("GET", "/api/v1/sessions/" + session.id() + "/events" + query, token, null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    return json(response);
  }

  private static List<String> ids(JsonNode page) {
    var ids = new ArrayList<String>();
    page.path("items").forEach(item -> ids.add(item.path("id").asString()));
    return ids;
  }

  private UUID professorAId() {
    return jdbc.queryForObject(
        "SELECT id FROM usuarios WHERE identity_subject = ?", UUID.class, TestUsers.PROFESSOR_A);
  }

  private static String reviewedPath(String eventId) {
    return "/api/v1/events/" + eventId + "/reviewed";
  }

  private static boolean isKind(JsonNode data, Enrolled enrolled, String kind) {
    return kind.equals(data.path("kind").asString())
        && enrolled.participationId().equals(data.path("participation_id").asString());
  }

  private static boolean hasId(JsonNode data, Map<String, Object> event) {
    return event.get("id").equals(data.path("id").asString());
  }

  private static String coordinator() {
    return MonitoringApi.token(
        TestUsers.COORDINATOR, TestUsers.COORDINATOR_REGISTRATION, "Coordenação", "coordenador");
  }

  private static String professorB() {
    return MonitoringApi.token(
        TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, "Professor B", "professor");
  }
}
