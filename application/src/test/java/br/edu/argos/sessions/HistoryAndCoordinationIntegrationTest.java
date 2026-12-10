package br.edu.argos.sessions;

import static br.edu.argos.support.MonitoringApi.PRESET_NO_AI;
import static br.edu.argos.support.MonitoringApi.PRESET_NO_AI_NO_CHAT;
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
import br.edu.argos.support.TestBroker;
import br.edu.argos.support.TestDatabase;
import br.edu.argos.support.TestUsers;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageBuilder;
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
 * Histórico e coordenação (SPEC-023, T28), de ponta a ponta com PostgreSQL e RabbitMQ reais, com o
 * professor A, o professor B e o coordenador: a visão institucional {@code GET
 * /coordination/sessions}, o histórico de uma sessão finalizada (CT-066), a consulta do coordenador
 * (CT-067), a negação ao professor B (CT-069), as tentativas de escrita (CT-068, TRN-12) e a
 * integridade histórica pela API (NFR-10, P-04).
 *
 * <p>Os eventos entram pelo lote real, com o teste no papel do cliente ({@link SimulatedClient}). A
 * evidência e o relatório pronto são gravados por SQL, porque a T23 ainda não existe e o download
 * já é coberto pela T27 (P-03, Q-12). A detecção de presença fica desligada para que nenhum evento
 * do servidor apareça entre as fotografias do NFR-10. Dados sintéticos.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class HistoryAndCoordinationIntegrationTest {

  @Container static final TestDatabase POSTGRES = new TestDatabase();

  @Container static final TestBroker BROKER = new TestBroker();

  private static final String COORDINATION = "/api/v1/coordination/sessions";
  private static final String SHA256 = "ab".repeat(32);

  @LocalServerPort private int port;

  @Autowired private JdbcTemplate jdbc;

  private MonitoringApi api;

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
    registry.add("argos.participation.presence-initial-delay", () -> "PT1H");
  }

  @BeforeEach
  void setUp() {
    api = new MonitoringApi(port);
  }

  // ------------------------------------------------------------ visão da coordenação (CA-01..04)

  @Test
  @DisplayName("CA-01, CA-02 e CT-067 — coordenação lista todas as sessões, com filtros e ordem")
  void coordenacaoListaComFiltros() throws Exception {
    var group = "T28-" + UUID.randomUUID().toString().substring(0, 8);
    var start = Instant.now();
    var a1 = create(MonitoringApi.professorA(), group + "A");
    var a2 = create(MonitoringApi.professorA(), group + "B");
    start(a2, MonitoringApi.professorA());
    end(a2, MonitoringApi.professorA());
    var b1 = create(professorB(), group + "A");
    start(b1, professorB());
    var c1 = create(coordinator(), group + "C");
    var since = "from=" + encode(start);

    // Todas, de todos os professores, inclusive as do coordenador e a em andamento (Q-07).
    var all = coordination(since + "&size=200");
    assertThat(ids(all)).containsExactly(c1.id(), b1.id(), a2.id(), a1.id());
    assertThat(all.path("total_items").asLong()).isEqualTo(4);
    for (var item : all.path("items")) {
      assertThat(item.has("code")).isFalse();
      assertThat(item.path("teacher").path("name").asString()).isNotBlank();
    }
    assertThat(statusOf(all, a2.id())).isEqualTo("finished");
    assertThat(statusOf(all, b1.id())).isEqualTo("in_progress");
    assertThat(statusOf(all, a1.id())).isEqualTo("created");

    // Q-01: professor responsável; id sem sessões dá página vazia.
    var teacherA = teacherOf(all, a1.id());
    var teacherB = teacherOf(all, b1.id());
    assertThat(teacherA).isNotEqualTo(teacherB);
    var byName = coordination(since + "&teacher_name=%20FESSOR%20b%20&size=1");
    assertThat(ids(byName)).containsExactly(b1.id());
    assertThat(byName.path("total_items").asLong()).isEqualTo(1);
    assertThat(ids(coordination(since + "&teacher_name=%25"))).isEmpty();
    assertThat(ids(coordination(since + "&teacher_id=" + teacherB))).containsExactly(b1.id());
    assertThat(ids(coordination(since + "&teacher_id=" + teacherA)))
        .containsExactly(a2.id(), a1.id());
    var nobody = coordination("teacher_id=" + UUID.randomUUID());
    assertThat(ids(nobody)).isEmpty();
    assertThat(nobody.path("total_items").asLong()).isZero();

    // Q-02: igualdade sem maiúsculas e sem espaços das pontas; vazio não filtra.
    var lower = encode("  " + (group + "A").toLowerCase() + " ");
    assertThat(ids(coordination(since + "&class_group=" + lower)))
        .containsExactly(b1.id(), a1.id());
    assertThat(ids(coordination(since + "&class_group=" + encode(group)))).isEmpty();
    assertThat(ids(coordination(since + "&class_group=%20%20&size=200"))).hasSize(4);

    // P-02 e Q-03: período pela data de criação, from inclusivo e to exclusivo.
    var createdA2 = encode(createdAt(all, a2.id()));
    assertThat(ids(coordination("from=" + createdA2 + "&size=200")))
        .containsExactly(c1.id(), b1.id(), a2.id());
    assertThat(ids(coordination(since + "&to=" + createdA2))).containsExactly(a1.id());
    assertThat(ids(coordination("from=" + createdA2 + "&to=" + createdA2))).isEmpty();

    // Estado e combinação (Q-05).
    assertThat(ids(coordination(since + "&status=finished"))).containsExactly(a2.id());
    assertThat(ids(coordination(since + "&status=in_progress"))).containsExactly(b1.id());
    assertThat(
            ids(
                coordination(
                    since + "&teacher_id=" + teacherA + "&class_group=" + encode(group + "A"))))
        .containsExactly(a1.id());
    assertThat(ids(coordination(since + "&teacher_id=" + teacherA + "&status=in_progress")))
        .isEmpty();

    // Q-06: paginação.
    var second = coordination(since + "&size=1&page=1");
    assertThat(ids(second)).containsExactly(b1.id());
    assertThat(second.path("total_items").asLong()).isEqualTo(4);
    assertThat(second.path("total_pages").asInt()).isEqualTo(4);
    var beyond = coordination(since + "&page=99");
    assertThat(ids(beyond)).isEmpty();
    assertThat(beyond.path("total_items").asLong()).isEqualTo(4);
  }

  @Test
  @DisplayName("CA-03 e CA-04 (TRN-11) — parâmetros inválidos e só o coordenador")
  void coordenacaoValidaEExigePapel() throws Exception {
    for (var query :
        List.of(
            "size=0",
            "size=201",
            "page=-1",
            "status=ended",
            "teacher_id=nao-e-uuid",
            "from=ontem",
            "class_group=" + "A".repeat(101))) {
      var response = api.send("GET", COORDINATION + "?" + query, coordinator(), null);
      assertThat(response.statusCode()).as(query).isEqualTo(400);
    }
    var now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    var inverted =
        api.send(
            "GET",
            COORDINATION + "?from=" + encode(now) + "&to=" + encode(now.minusSeconds(1)),
            coordinator(),
            null);
    assertThat(inverted.statusCode()).isEqualTo(400);
    var error = json(inverted).path("errors").get(0);
    assertThat(error.path("field").asString()).isEqualTo("to");
    assertThat(error.path("message").asString()).isEqualTo("deve ser igual ou posterior a from");

    assertThat(api.send("GET", COORDINATION, null, null).statusCode()).isEqualTo(401);
    for (var token : List.of(MonitoringApi.professorA(), professorB(), participant())) {
      assertThat(api.send("GET", COORDINATION, token, null).statusCode()).isEqualTo(403);
    }
    assertThat(api.send("GET", COORDINATION, coordinator(), null).statusCode()).isEqualTo(200);
  }

  // ----------------------------------------------------------- histórico (CT-066, CT-067, CT-069)

  @Test
  @DisplayName("CT-066, CT-067, CT-069 e TRN-11 — histórico da sessão finalizada do professor A")
  void historicoDaSessaoFinalizada() throws Exception {
    var history = finishedHistory();
    var id = history.session().id();
    var owner = MonitoringApi.professorA();

    // CT-066: o professor A encontra a sessão no próprio histórico e lê tudo.
    assertThat(ids(read("/api/v1/sessions?status=finished&size=200", owner))).contains(id);
    var session = read("/api/v1/sessions/" + id, owner);
    assertThat(session.path("status").asString()).isEqualTo("finished");
    assertThat(session.path("ended_at").asString()).isNotBlank();
    var participations = read("/api/v1/sessions/" + id + "/participations", owner);
    assertThat(participations.findValuesAsString("id"))
        .contains(history.participant().participationId());
    var alerts = read("/api/v1/sessions/" + id + "/events?classification=alert", owner);
    assertThat(ids(alerts)).contains(history.alertId());
    assertThat(types(alerts)).contains("process_started", "windows_user_mismatch");
    var alert = item(alerts, history.alertId());
    assertThat(alert.path("evidence").path("id").asString()).isEqualTo(history.evidenceId());
    assertThat(alert.path("evidence").path("status").asString()).isEqualTo("received");
    assertThat(alert.path("evidence").path("sha256").asString()).isEqualTo(SHA256);
    var records = read("/api/v1/sessions/" + id + "/events?classification=record", owner);
    assertThat(ids(records)).contains(history.recordId());
    var reports = read("/api/v1/sessions/" + id + "/reports", owner);
    assertThat(reports.findValuesAsString("id")).containsExactly(history.reportId());
    var report = read("/api/v1/reports/" + history.reportId(), owner);
    assertThat(report.path("status").asString()).isEqualTo("ready");
    assertThat(report.path("pages").asInt()).isEqualTo(2);

    // CT-067 e TRN-11: o coordenador encontra a sessão do professor A e lê o mesmo conteúdo.
    var teacherA = session.path("teacher").path("id").asString();
    assertThat(
            ids(
                read(
                    COORDINATION + "?teacher_id=" + teacherA + "&status=finished&size=200",
                    coordinator())))
        .contains(id);
    for (var path : history.readPaths()) {
      assertThat(read(path, coordinator())).as(path).isEqualTo(read(path, owner));
    }

    // CT-069 e TRN-11: o professor B não lê nada da sessão de A, nem a evidência e o relatório.
    var denied = new ArrayList<>(history.readPaths());
    denied.add("/api/v1/sessions/" + id + "/stream");
    denied.add("/api/v1/reports/" + history.reportId() + "/download");
    denied.add("/api/v1/evidence/" + history.evidenceId() + "/content");
    for (var path : denied) {
      var response = api.send("GET", path, professorB(), null);
      assertThat(response.statusCode()).as(path).isEqualTo(403);
      assertThat(response.body()).as(path).doesNotContain(history.alertId());
    }
    assertThat(ids(read("/api/v1/sessions?size=200", professorB()))).doesNotContain(id);
  }

  // ------------------------------------------------------ escrita e integridade (CT-068, NFR-10)

  @Test
  @DisplayName("CT-068, TRN-12 e NFR-10 — tentativas de alteração recusadas e histórico intacto")
  void historicoNaoMudaComTentativasDeAlteracao() throws Exception {
    var history = finishedHistory();
    var before = snapshot(history);
    // A fotografia cobre linhas reais de cada parte do histórico.
    assertThat(rows(before, "participacoes")).isEqualTo(1);
    assertThat(rows(before, "conexoes")).isEqualTo(1);
    assertThat(rows(before, "eventos")).isGreaterThanOrEqualTo(4);
    assertThat(rows(before, "evidencias")).isEqualTo(1);
    assertThat(rows(before, "relatorios")).isEqualTo(1);

    // Q-09: o coordenador, o professor B e o participante não conduzem a sessão de A.
    var outsiders =
        List.of(coordinator(), professorB(), history.participant().participant().token());
    for (var token : outsiders) {
      for (var attempt : conductAttempts(history)) {
        assertThat(attempt.send(api, token).statusCode()).as(attempt.toString()).isEqualTo(403);
      }
    }
    // Q-10: não há rota de alteração nem de exclusão do histórico, nem para o dono.
    for (var token : List.of(coordinator(), professorB(), MonitoringApi.professorA())) {
      for (var attempt : unmappedWrites(history)) {
        assertThat(attempt.send(api, token).statusCode()).as(attempt.toString()).isEqualTo(403);
      }
    }
    // Na sessão finalizada, nem o dono conduz (T13, T14, T54).
    for (var attempt : conductAttempts(history)) {
      if (attempt.path().endsWith("/reviewed")) {
        continue; // Marcar alerta continua valendo depois do fim, só para o dono (018-Q-11).
      }
      assertThat(attempt.send(api, MonitoringApi.professorA()).statusCode())
          .as(attempt.toString())
          .isEqualTo(409);
    }

    // NFR-10: consultas e linhas do banco iguais às de antes.
    assertThat(snapshot(history)).isEqualTo(before);
  }

  @Test
  @DisplayName("CT-067 e TRN-12 — coordenador acompanha a sessão em andamento de A, sem conduzir")
  void coordenadorNaSessaoEmAndamento() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    var approved = api.enrollAndApprove(session);
    api.start(session);
    var pending = api.enroll(session);
    var client = api.client(approved);
    var alert =
        client.signed(
            1,
            Draft.alert("process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe")));
    assertThat(api.events(approved, SimulatedClient.batch(alert)).statusCode()).isEqualTo(202);
    var alertId = (String) alert.get("id");
    awaitEvents(session.id(), List.of(alertId));

    // Inclusive ao vivo (RF-49, PT-PD-11).
    assertThat(ids(read(COORDINATION + "?status=in_progress&size=200", coordinator())))
        .contains(session.id());
    var history =
        new History(session, approved, alertId, alertId, UUID.randomUUID().toString(), null);
    for (var path : history.readPaths()) {
      assertThat(api.send("GET", path, coordinator(), null).statusCode()).as(path).isEqualTo(200);
    }
    var pendingHistory =
        new History(session, pending, alertId, alertId, UUID.randomUUID().toString(), null);
    var before = snapshot(history);

    for (var attempt : conductAttempts(history)) {
      assertThat(attempt.send(api, coordinator()).statusCode())
          .as(attempt.toString())
          .isEqualTo(403);
    }
    for (var attempt : conductAttempts(pendingHistory)) {
      assertThat(attempt.send(api, coordinator()).statusCode())
          .as(attempt.toString())
          .isEqualTo(403);
    }

    assertThat(snapshot(history)).isEqualTo(before);
    assertThat(read("/api/v1/sessions/" + session.id(), coordinator()).path("status").asString())
        .isEqualTo("in_progress");
    var reviewed =
        read("/api/v1/sessions/" + session.id() + "/events?reviewed=false", coordinator());
    assertThat(ids(reviewed)).contains(alertId);
  }

  // ------------------------------------------------------------------------------- montagem

  /** Sessão finalizada do professor A, com tudo o que o histórico guarda. */
  private record History(
      Session session,
      Enrolled participant,
      String alertId,
      String recordId,
      String evidenceId,
      String reportId) {

    /** Leituras do histórico, iguais para o dono e para o coordenador. */
    List<String> readPaths() {
      var base = "/api/v1/sessions/" + session.id();
      var paths =
          new ArrayList<>(
              List.of(
                  base,
                  base + "/participations",
                  base + "/events?size=200",
                  base + "/events?classification=alert&size=200",
                  base + "/reports"));
      if (reportId != null) {
        paths.add("/api/v1/reports/" + reportId);
      }
      return paths;
    }
  }

  private History finishedHistory() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    // Outro usuário do Windows: alerta do servidor windows_user_mismatch (013-Q-16).
    var participant = api.enroll(session, "outro.usuario");
    api.approve(participant);
    api.start(session);
    var client = api.client(participant);
    var evidenceId = UUID.randomUUID();
    var alert =
        client.signed(
            1,
            Draft.alert("process_started", "ChatGPT (aplicativo)", Map.of("name", "ChatGPT.exe"))
                .withPrint(evidenceId, SHA256));
    var record = client.signed(2, Draft.record("window_focus_changed", Map.of("title", "Prova")));
    assertThat(api.events(participant, SimulatedClient.batch(alert, record)).statusCode())
        .isEqualTo(202);
    var alertId = (String) alert.get("id");
    var recordId = (String) record.get("id");
    awaitEvents(session.id(), List.of(alertId, recordId));
    // A T20 já cria a publicação do print. O fixture fornece o aviso no wire da T22.
    var receipt =
        """
        {"evidence_id":"%s","storage_key":"sessoes/%s/%s/%s.jpg","sha256":"%s",
         "size_bytes":1024,"received_at":"%s"}
        """
            .formatted(
                evidenceId,
                session.id(),
                participant.participationId(),
                evidenceId,
                SHA256,
                Instant.now());
    BROKER
        .admin()
        .send(
            "argos.evidencias",
            "api.evidencias.recebidas",
            MessageBuilder.withBody(receipt.getBytes(StandardCharsets.UTF_8))
                .setMessageId(evidenceId.toString())
                .setContentType("application/json")
                .build());
    await()
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForList(
                            "SELECT status_evidencia::text FROM evidencias WHERE id = ?",
                            String.class,
                            evidenceId))
                    .containsExactly("recebida"));
    api.end(session);

    // Relatório pedido pelo dono depois do fim (022-Q-01) e pronto por SQL (Q-12).
    var requested =
        api.send(
            "POST",
            "/api/v1/sessions/" + session.id() + "/reports",
            MonitoringApi.professorA(),
            "{\"type\":\"general\"}");
    assertThat(requested.statusCode()).as(requested.body()).isEqualTo(202);
    var reportId = json(requested).path("id").asString();
    jdbc.update(
        """
        UPDATE relatorios
           SET status_geracao = 'pronto', processamento_iniciado_em = now(), gerado_em = now(),
               storage_key = ?, sha256 = ?, paginas = 2
         WHERE id = ?
        """,
        "relatorios/" + session.id() + "/" + reportId + ".pdf",
        "cd".repeat(32),
        UUID.fromString(reportId));
    return new History(session, participant, alertId, recordId, evidenceId.toString(), reportId);
  }

  /** Operações de condução da SPEC-007 (regra SESSION_CONDUCT) sobre a sessão do histórico. */
  private static List<Attempt> conductAttempts(History history) {
    var session = "/api/v1/sessions/" + history.session().id();
    var participation = "/api/v1/participations/" + history.participant().participationId();
    var deadline = Instant.now().plus(Duration.ofHours(1)).truncatedTo(ChronoUnit.SECONDS);
    return List.of(
        new Attempt("PATCH", session, "{\"preset_id\":\"" + PRESET_NO_AI_NO_CHAT + "\"}"),
        new Attempt("POST", session + "/code", null),
        new Attempt("POST", session + "/start", null),
        new Attempt("POST", session + "/end", null),
        new Attempt("PATCH", session + "/deadline", "{\"deadline\":\"" + deadline + "\"}"),
        new Attempt("POST", participation + "/approve", null),
        new Attempt("POST", participation + "/reject", null),
        new Attempt(
            "POST",
            participation + "/connections/" + history.participant().connectionId() + "/authorize",
            null),
        new Attempt("POST", "/api/v1/events/" + history.alertId() + "/reviewed", null));
  }

  /** Alterações e exclusões sem rota (Q-10): caem no denyAll da SPEC-007. */
  private static List<Attempt> unmappedWrites(History history) {
    var session = "/api/v1/sessions/" + history.session().id();
    var participation = "/api/v1/participations/" + history.participant().participationId();
    var event = "/api/v1/events/" + history.alertId();
    var report = "/api/v1/reports/" + history.reportId();
    var body = "{\"status\":\"created\"}";
    return List.of(
        new Attempt("PUT", session, body),
        new Attempt("DELETE", session, null),
        new Attempt("DELETE", session + "/participations", null),
        new Attempt("DELETE", session + "/events", null),
        new Attempt("PUT", participation, body),
        new Attempt("PATCH", participation, body),
        new Attempt("DELETE", participation, null),
        new Attempt("PUT", event, "{\"classification\":\"record\"}"),
        new Attempt("PATCH", event, "{\"classification\":\"record\"}"),
        new Attempt("DELETE", event, null),
        new Attempt("DELETE", event + "/reviewed", null),
        new Attempt("PUT", report, body),
        new Attempt("DELETE", report, null),
        new Attempt("DELETE", "/api/v1/evidence/" + history.evidenceId(), null));
  }

  private record Attempt(String method, String path, String body) {

    HttpResponse<String> send(MonitoringApi api, String token) throws Exception {
      return api.send(method, path, token, body);
    }

    @Override
    public String toString() {
      return method + " " + path;
    }
  }

  /**
   * Fotografia do NFR-10 (Q-11): as leituras do dono e do coordenador e, por tabela, a contagem e o
   * md5 das linhas da sessão, em ordem de id.
   */
  private Map<String, Object> snapshot(History history) throws Exception {
    var snapshot = new LinkedHashMap<String, Object>();
    for (var path : history.readPaths()) {
      snapshot.put("dono " + path, read(path, MonitoringApi.professorA()));
      snapshot.put("coordenador " + path, read(path, coordinator()));
    }
    var session = UUID.fromString(history.session().id());
    var participations = "SELECT id FROM participacoes WHERE sessao_id = ?";
    var connections = "SELECT id FROM conexoes WHERE participacao_id IN (" + participations + ")";
    var events = "SELECT id FROM eventos WHERE conexao_id IN (" + connections + ")";
    var tables =
        Map.of(
            "sessoes_avaliacao", "id = ?",
            "versoes_blacklist_sessao", "sessao_id = ?",
            "participacoes", "sessao_id = ?",
            "conexoes", "participacao_id IN (" + participations + ")",
            "eventos", "conexao_id IN (" + connections + ")",
            "evidencias", "evento_id IN (" + events + ")",
            "relatorios", "sessao_id = ?");
    for (var table : new TreeMap<>(tables).entrySet()) {
      snapshot.put(
          table.getKey(),
          jdbc.queryForMap(
              "SELECT count(*) AS linhas, md5(string_agg(t::text, '|' ORDER BY t.id)) AS hash"
                  + " FROM "
                  + table.getKey()
                  + " t WHERE "
                  + table.getValue(),
              session));
    }
    return snapshot;
  }

  // --------------------------------------------------------------------------------- apoio

  private static long rows(Map<String, Object> snapshot, String table) {
    return ((Number) ((Map<?, ?>) snapshot.get(table)).get("linhas")).longValue();
  }

  private Session create(String token, String classGroup) throws Exception {
    var deadline = Instant.now().plus(Duration.ofHours(2)).truncatedTo(ChronoUnit.SECONDS);
    var response =
        api.send(
            "POST",
            "/api/v1/sessions",
            token,
            """
            {"title":"Prova sintética T28","class_group":"%s","deadline":"%s","preset_id":"%s"}
            """
                .formatted(classGroup, deadline, PRESET_NO_AI));
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    // Datas de criação distintas, para a ordem não depender do desempate por id.
    Thread.sleep(5);
    return new Session(
        json(response).path("id").asString(), json(response).path("code").asString());
  }

  private void start(Session session, String token) throws Exception {
    var response = api.send("POST", "/api/v1/sessions/" + session.id() + "/start", token, null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
  }

  private void end(Session session, String token) throws Exception {
    var response = api.send("POST", "/api/v1/sessions/" + session.id() + "/end", token, null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
  }

  private void awaitEvents(String sessionId, List<String> eventIds) {
    await()
        .atMost(Duration.ofSeconds(20))
        .untilAsserted(
            () ->
                assertThat(
                        ids(
                            read(
                                "/api/v1/sessions/" + sessionId + "/events?size=200",
                                MonitoringApi.professorA())))
                    .containsAll(eventIds));
  }

  private JsonNode coordination(String query) throws Exception {
    return read(COORDINATION + "?" + query, coordinator());
  }

  private JsonNode read(String path, String token) throws Exception {
    var response = api.send("GET", path, token, null);
    assertThat(response.statusCode()).as(path + " " + response.body()).isEqualTo(200);
    return json(response);
  }

  private static List<String> ids(JsonNode page) {
    var ids = new ArrayList<String>();
    page.path("items").forEach(item -> ids.add(item.path("id").asString()));
    return ids;
  }

  private static List<String> types(JsonNode page) {
    var types = new ArrayList<String>();
    page.path("items").forEach(item -> types.add(item.path("type").asString()));
    return types;
  }

  private static JsonNode item(JsonNode page, String id) {
    for (var item : page.path("items")) {
      if (id.equals(item.path("id").asString())) {
        return item;
      }
    }
    throw new AssertionError("item ausente: " + id);
  }

  private static String statusOf(JsonNode page, String id) {
    return item(page, id).path("status").asString();
  }

  private static String teacherOf(JsonNode page, String id) {
    return item(page, id).path("teacher").path("id").asString();
  }

  private static Instant createdAt(JsonNode page, String id) {
    return Instant.parse(item(page, id).path("created_at").asString());
  }

  private static String encode(Object value) {
    return URLEncoder.encode(String.valueOf(value), StandardCharsets.UTF_8);
  }

  private static String coordinator() {
    return MonitoringApi.token(
        TestUsers.COORDINATOR, TestUsers.COORDINATOR_REGISTRATION, "Coordenação", "coordenador");
  }

  private static String professorB() {
    return MonitoringApi.token(
        TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, "Professor B", "professor");
  }

  private static String participant() {
    return MonitoringApi.token(
        TestUsers.PARTICIPANT, TestUsers.PARTICIPANT_REGISTRATION, "Participante", "participante");
  }
}
