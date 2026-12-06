package br.edu.argos.participation;

import static br.edu.argos.support.MonitoringApi.PRESET_NO_AI;
import static br.edu.argos.support.MonitoringApi.computerHash;
import static br.edu.argos.support.MonitoringApi.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.edu.argos.participation.usecases.DetectDisconnectionsUseCase;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.MonitoringApi;
import br.edu.argos.support.MonitoringApi.Enrolled;
import br.edu.argos.support.MonitoringApi.Participant;
import br.edu.argos.support.MonitoringApi.Session;
import br.edu.argos.support.SimulatedClient;
import br.edu.argos.support.SimulatedClient.Draft;
import br.edu.argos.support.TestBroker;
import br.edu.argos.support.TestUsers;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import tools.jackson.databind.JsonNode;

/**
 * Troca de computador, volta depois de queda de rede ou reinício e conexão simultânea (SPEC-028),
 * com PostgreSQL e RabbitMQ reais. O teste faz o papel dos dois clientes (T24), com o {@link
 * SimulatedClient} para os eventos assinados. A detecção de presença agendada fica desligada: os
 * casos de desconexão recuam os horários no banco e chamam o caso de uso. Dados sintéticos.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class ComputerSwitchIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  @Container static final TestBroker BROKER = new TestBroker();

  @LocalServerPort private int port;

  @Autowired private JdbcTemplate jdbc;
  @Autowired private DetectDisconnectionsUseCase detectDisconnections;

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
    registry.add("argos.monitoring.gap-check-interval", () -> "PT0.2S");
    registry.add("argos.monitoring.gap-grace", () -> "PT1S");
    registry.add("argos.sessions.deadline-check-interval", () -> "PT1H");
    registry.add("argos.participation.presence-initial-delay", () -> "PT1H");
  }

  @BeforeEach
  void setUp() {
    api = new MonitoringApi(port);
  }

  // ---------------------------------------------------------------- CT-032, DER-005, TRN-22

  @Test
  @DisplayName("CT-032, DER-005 e TRN-22 — troca de computador autorizada pelo professor")
  void ct032Der005Trn22TrocaDeComputador() throws Exception {
    var session = startedSession();
    var participant = Participant.next();
    var hashA = computerHash();
    var a = api.enrollOn(session, participant, hashA);
    api.approve(a);
    var clientA = api.client(a);
    assertThat(api.events(a, SimulatedClient.batch(clientA.signed(1, monitoringStarted()))))
        .extracting(HttpResponse::statusCode)
        .isEqualTo(202);

    // Na máquina nova, o aluno pede ingresso com o código: mesma participação, conexão nova.
    var hashB = computerHash();
    var request = api.enroll(session, participant, hashB, null);
    assertThat(request.statusCode()).as(request.body()).isEqualTo(201);
    var body = json(request);
    assertThat(body.path("participation_id").asString()).isEqualTo(a.participationId());
    assertThat(body.path("connection_id").asString()).isNotEqualTo(a.connectionId());
    assertThat(body.path("status").asString()).isEqualTo("pending");
    var b = new Enrolled(a.participationId(), body.path("connection_id").asString(), participant);
    assertThat(participationsOf(session, participant)).isEqualTo(1);
    assertThat(connectionRow(a.connectionId()).get("encerrado_em")).isNull();
    assertThat(connectionRow(b.connectionId()).get("encerrado_em")).isNull();

    // A dashboard vê as duas conexões; só a nova aguarda a autorização.
    var listed = participation(session, a.participationId());
    assertThat(listed.path("status").asString()).isEqualTo("approved");
    assertThat(listed.path("connections")).hasSize(2);
    assertThat(connection(listed, a.connectionId()).path("awaiting_authorization").asBoolean())
        .isFalse();
    assertThat(connection(listed, b.connectionId()).path("awaiting_authorization").asBoolean())
        .isTrue();

    // TRN-22: antes da autorização, a conexão nova não é monitorada.
    var waiting = json(api.heartbeat(b, 0, false));
    assertThat(waiting.path("participation_status").asString()).isEqualTo("pending");
    assertThat(waiting.has("hmac_key")).isFalse();
    assertThat(waiting.has("proof_token")).isFalse();
    assertThat(waiting.has("blacklist")).isFalse();
    assertThat(serverEvents(b.connectionId(), "hmac_key_reissued")).isEmpty();
    var refused =
        api.events(
            b,
            SimulatedClient.batch(
                SimulatedClient.withoutKey(b.connectionId()).unsigned(1, monitoringStarted())));
    assertThat(refused.statusCode()).as(refused.body()).isEqualTo(403);
    var stillActive = json(api.heartbeat(a, 1, true));
    assertThat(stillActive.path("participation_status").asString()).isEqualTo("approved");
    assertThat(stillActive.has("proof_token")).isTrue();

    // CT-092 e erros: só o professor dono autoriza, e só a conexão que aguarda.
    assertThat(api.authorize(professorB(), a.participationId(), b.connectionId()).statusCode())
        .isEqualTo(403);
    assertThat(api.authorize(coordinator(), a.participationId(), b.connectionId()).statusCode())
        .isEqualTo(403);
    assertThat(
            api.authorize(professorA(), a.participationId(), UUID.randomUUID().toString())
                .statusCode())
        .isEqualTo(404);
    var other = api.enrollAndApprove(session);
    assertThat(api.authorize(professorA(), a.participationId(), other.connectionId()).statusCode())
        .isEqualTo(404);
    assertThat(api.authorize(professorA(), a.participationId(), a.connectionId()).statusCode())
        .isEqualTo(409);
    assertThat(serverEvents(b.connectionId(), "computer_switch_authorized")).isEmpty();

    // O professor autoriza: a antiga é encerrada e fica computer_switch_authorized.
    var authorized = api.authorize(professorA(), a.participationId(), b.connectionId());
    assertThat(authorized.statusCode()).as(authorized.body()).isEqualTo(200);
    var connection = json(authorized);
    var teacherId = userIdOf(TestUsers.PROFESSOR_A_REGISTRATION);
    assertThat(connection.path("id").asString()).isEqualTo(b.connectionId());
    assertThat(connection.path("awaiting_authorization").asBoolean()).isFalse();
    assertThat(connection.path("swap_authorized_by").asString()).isEqualTo(teacherId);
    assertThat(connectionRow(a.connectionId()).get("status_conexao")).isEqualTo("encerrada");
    assertThat(connectionRow(a.connectionId()).get("encerrado_em")).isNotNull();
    assertThat(connectionRow(b.connectionId()).get("troca_autorizada_por_id").toString())
        .isEqualTo(teacherId);
    var switched = serverEvents(b.connectionId(), "computer_switch_authorized");
    assertThat(switched).hasSize(1);
    assertThat(switched.getFirst())
        .containsEntry("origem", "servidor")
        .containsEntry("classificacao", "registro")
        .containsEntry("numero_sequencia", null)
        .containsEntry("assinatura", null);
    assertThat(ApiHttpTest.json(switched.getFirst().get("dados_evento").toString()))
        .isEqualTo(ApiHttpTest.json("{\"previous_connection_id\":\"" + a.connectionId() + "\"}"));
    // Não é interrupção nem saída.
    assertThat(serverEvents(a.connectionId(), "participant_disconnected")).isEmpty();
    assertThat(serverEvents(a.connectionId(), "participant_left")).isEmpty();
    assertThat(api.authorize(professorA(), a.participationId(), b.connectionId()).statusCode())
        .isEqualTo(409);

    // A antiga foi substituída; a nova recebe as credenciais e os eventos dela são aceitos.
    assertThat(api.heartbeat(a, 1, true).statusCode()).isEqualTo(409);
    assertThat(
            api.events(a, SimulatedClient.batch(clientA.signed(2, monitoringStarted())))
                .statusCode())
        .isEqualTo(409);
    var monitored = json(api.heartbeat(b, 0, true));
    assertThat(monitored.path("participation_status").asString()).isEqualTo("approved");
    assertThat(monitored.has("proof_token")).isTrue();
    var clientB = api.client(b);
    assertThat(
            api.events(b, SimulatedClient.batch(clientB.signed(1, monitoringStarted())))
                .statusCode())
        .isEqualTo(202);
    await().atMost(Duration.ofSeconds(15)).until(() -> clientEvents(b.connectionId()) == 1);

    // DER-005: uma participação, duas conexões em computadores diferentes; histórico único.
    var rows =
        jdbc.queryForList(
            "SELECT participacao_id::text AS participacao_id, computador_id FROM conexoes"
                + " WHERE participacao_id = ?::uuid ORDER BY ingressado_em",
            a.participationId());
    assertThat(rows).hasSize(2);
    assertThat(rows.get(0).get("computador_id")).isNotEqualTo(rows.get(1).get("computador_id"));
    assertThat(participationsOf(session, participant)).isEqualTo(1);
    assertThat(participationStatus(a.participationId())).isEqualTo("confirmado");
    assertThat(participation(session, a.participationId()).path("connections")).hasSize(2);
    assertThat(clientEvents(a.connectionId())).isEqualTo(1);
  }

  @Test
  @DisplayName("CT-032 — sessão finalizada e participação não aprovada: 409 e nada muda")
  void autorizacaoForaDeEstado() throws Exception {
    var session = startedSession();
    var participant = Participant.next();
    var a = api.enrollOn(session, participant, computerHash());
    // Pendente em outro computador é o pedido da T14: troca a conexão, sem nada para autorizar.
    var moved = api.enrollOn(session, participant, computerHash());
    assertThat(api.authorize(professorA(), a.participationId(), moved.connectionId()).statusCode())
        .isEqualTo(409);

    api.approve(moved);
    var b = api.enrollOn(session, participant, computerHash());
    api.end(session);
    assertThat(api.authorize(professorA(), a.participationId(), b.connectionId()).statusCode())
        .isEqualTo(409);
    assertThat(connectionRow(b.connectionId()).get("troca_autorizada_por_id")).isNull();
    assertThat(serverEvents(b.connectionId(), "computer_switch_authorized")).isEmpty();
  }

  @Test
  @DisplayName("Q-01 — outro pedido de troca, volta ao computador em uso e saída com a que aguarda")
  void pedidosDeParticipacaoAprovada() throws Exception {
    var session = startedSession();
    var participant = Participant.next();
    var hashA = computerHash();
    var a = api.enrollOn(session, participant, hashA);
    api.approve(a);

    // Repetição no mesmo computador novo: mesma conexão.
    var hashB = computerHash();
    var b = api.enrollOn(session, participant, hashB);
    assertThat(api.enrollOn(session, participant, hashB).connectionId())
        .isEqualTo(b.connectionId());

    // Pedido num terceiro computador: a que aguardava é encerrada e substituída.
    var c = api.enrollOn(session, participant, computerHash());
    assertThat(c.connectionId()).isNotIn(a.connectionId(), b.connectionId());
    assertThat(connectionRow(b.connectionId()).get("status_conexao")).isEqualTo("encerrada");
    assertThat(api.heartbeat(b, 0, false).statusCode()).isEqualTo(409);

    // A conexão que aguarda não é monitorada: sem desconexão, mesmo sem heartbeat.
    age(c.connectionId(), Duration.ofMinutes(2));
    detectDisconnections.execute(Instant.now());
    assertThat(serverEvents(c.connectionId(), "participant_disconnected")).isEmpty();

    // De volta ao computador em uso: mesmos ids e aprovada, sem nova aprovação; a que aguardava
    // é encerrada. O usuário do Windows agora diverge: um alerta na conexão ativa.
    var back = api.enroll(session, participant, hashA, "outro.usuario");
    assertThat(back.statusCode()).as(back.body()).isEqualTo(201);
    assertThat(json(back).path("connection_id").asString()).isEqualTo(a.connectionId());
    assertThat(json(back).path("status").asString()).isEqualTo("approved");
    assertThat(connectionRow(c.connectionId()).get("status_conexao")).isEqualTo("encerrada");
    assertThat(serverEvents(a.connectionId(), "windows_user_mismatch")).hasSize(1);
    assertThat(api.enroll(session, participant, hashA, "outro.usuario").statusCode())
        .isEqualTo(201);
    assertThat(serverEvents(a.connectionId(), "windows_user_mismatch")).hasSize(1);
    assertThat(participationStatus(a.participationId())).isEqualTo("confirmado");

    // Saída com uma conexão aguardando: participant_left na ativa, as duas encerradas (Q-08).
    var d = api.enrollOn(session, participant, computerHash());
    var leave =
        api.send(
            "POST",
            "/api/v1/participations/" + a.participationId() + "/leave",
            participant.token(),
            null);
    assertThat(leave.statusCode()).as(leave.body()).isEqualTo(200);
    assertThat(serverEvents(a.connectionId(), "participant_left")).hasSize(1);
    assertThat(serverEvents(d.connectionId(), "participant_left")).isEmpty();
    assertThat(connectionRow(d.connectionId()).get("status_conexao")).isEqualTo("encerrada");
  }

  // ---------------------------------------------------------------- CT-030

  @Test
  @DisplayName("CT-030 — retorno após queda de rede: desconexão e volta na mesma conexão")
  void ct030RetornoAposQuedaDeRede() throws Exception {
    var session = startedSession();
    var a = api.enrollAndApprove(session);
    assertThat(api.heartbeat(a, 0, false).statusCode()).isEqualTo(200);

    // Rede interrompida: sem heartbeat por mais de 15 s.
    ageAll(a, Duration.ofSeconds(60));
    detectDisconnections.execute(Instant.now());
    assertThat(connectionRow(a.connectionId()).get("status_conexao")).isEqualTo("offline");

    // A rede volta: o cliente continua na mesma conexão, sem código e sem nova aprovação.
    var back = json(api.heartbeat(a, 0, true));
    assertThat(back.path("participation_status").asString()).isEqualTo("approved");
    assertThat(back.has("proof_token")).isTrue();
    assertThat(connectionRow(a.connectionId()).get("status_conexao")).isEqualTo("online");
    var disconnected = serverEvents(a.connectionId(), "participant_disconnected");
    var reconnected = serverEvents(a.connectionId(), "participant_reconnected");
    assertThat(disconnected).hasSize(1);
    assertThat(reconnected).hasSize(1);
    assertThat(disconnected.getFirst())
        .containsEntry("origem", "servidor")
        .containsEntry("classificacao", "alerta");
    assertThat(reconnected.getFirst())
        .containsEntry("origem", "servidor")
        .containsEntry("classificacao", "registro");
    // O intervalo fica entre os dois eventos do servidor.
    assertThat(((Timestamp) disconnected.getFirst().get("ocorrido_em")).toInstant())
        .isBefore(((Timestamp) reconnected.getFirst().get("ocorrido_em")).toInstant());
    assertThat(participationStatus(a.participationId())).isEqualTo("confirmado");
    assertThat(connectionsOf(a.participationId())).isEqualTo(1);
    assertThat(serverEvents(a.connectionId(), "simultaneous_connection")).isEmpty();
  }

  // ---------------------------------------------------------------- CT-031

  @Test
  @DisplayName("CT-031 — retorno após reinício: sem nova aprovação nem falso alerta de lacuna")
  void ct031RetornoAposReinicio() throws Exception {
    var session = startedSession();
    var participant = Participant.next();
    var hash = computerHash();
    var a = api.enrollOn(session, participant, hash);
    api.approve(a);
    var client = api.client(a);
    var before =
        api.events(
            a,
            SimulatedClient.batch(
                client.signed(1, monitoringStarted()),
                client.signed(2, focus("Editor")),
                client.signed(3, focus("Terminal"))));
    assertThat(before.statusCode()).as(before.body()).isEqualTo(202);
    await().atMost(Duration.ofSeconds(15)).until(() -> clientEvents(a.connectionId()) == 3);

    // Reinício: o computador fica fora por mais de 15 s e o cliente perde a chave (memória).
    ageAll(a, Duration.ofSeconds(60));
    detectDisconnections.execute(Instant.now());
    // Sem rede depois do reinício: o evento 4 sai sem HMAC, com a sequência contínua.
    var offline = client.unsigned(4, monitoringStarted());

    // O aluno faz login de novo e o cliente volta na conexão guardada, sem código (Q-12).
    api.renewKey(client, a, 4);
    var after =
        api.events(
            a,
            SimulatedClient.batch(
                offline, client.signed(5, focus("Editor")), client.signed(6, focus("Navegador"))));
    assertThat(after.statusCode()).as(after.body()).isEqualTo(202);
    await().atMost(Duration.ofSeconds(15)).until(() -> clientEvents(a.connectionId()) == 6);

    // Sem lacuna falsa: a chave nova abre outra cadeia a partir da sequência 5 (015-P-01).
    await()
        .during(Duration.ofSeconds(2))
        .atMost(Duration.ofSeconds(6))
        .until(() -> serverEvents(a.connectionId(), "event_chain_broken").isEmpty());
    var reissued = serverEvents(a.connectionId(), "hmac_key_reissued");
    assertThat(reissued).hasSize(2);
    assertThat(ApiHttpTest.json(reissued.getLast().get("dados_evento").toString()))
        .isEqualTo(ApiHttpTest.json("{\"from_sequence\":5}"));
    assertThat(serverEvents(a.connectionId(), "client_restarted_offline")).hasSize(1);
    assertThat(serverEvents(a.connectionId(), "participant_disconnected")).hasSize(1);
    assertThat(serverEvents(a.connectionId(), "participant_reconnected")).hasSize(1);
    assertThat(participationStatus(a.participationId())).isEqualTo("confirmado");

    // Se o cliente não guardou a conexão, o pedido com o código no mesmo computador a devolve.
    var again = api.enroll(session, participant, hash, null);
    assertThat(again.statusCode()).as(again.body()).isEqualTo(201);
    assertThat(json(again).path("connection_id").asString()).isEqualTo(a.connectionId());
    assertThat(json(again).path("status").asString()).isEqualTo("approved");
    assertThat(connectionsOf(a.participationId())).isEqualTo(1);
  }

  // ---------------------------------------------------------------- CT-052

  @Test
  @DisplayName("CT-052 — conexão simultânea: alerta do servidor, um por episódio")
  void ct052ConexaoSimultanea() throws Exception {
    var session = startedSession();
    var participant = Participant.next();
    var a = api.enrollOn(session, participant, computerHash());
    api.approve(a);
    assertThat(api.heartbeat(a, 0, false).statusCode()).isEqualTo(200);

    // O mesmo participante abre o cliente em outro computador com o cliente A dando sinal.
    var b = api.enrollOn(session, participant, computerHash());
    var alerts = serverEvents(b.connectionId(), "simultaneous_connection");
    assertThat(alerts).hasSize(1);
    assertThat(alerts.getFirst())
        .containsEntry("origem", "servidor")
        .containsEntry("classificacao", "alerta")
        .containsEntry("numero_sequencia", null)
        .containsEntry("assinatura", null);
    assertThat(ApiHttpTest.json(alerts.getFirst().get("dados_evento").toString()))
        .isEqualTo(ApiHttpTest.json("{\"other_connection_id\":\"" + a.connectionId() + "\"}"));

    // Os dois continuam mandando heartbeat: o alerta não se repete.
    assertThat(api.heartbeat(a, 0, true).statusCode()).isEqualTo(200);
    assertThat(api.heartbeat(b, 0, false).statusCode()).isEqualTo(200);
    assertThat(api.heartbeat(a, 0, true).statusCode()).isEqualTo(200);
    assertThat(simultaneous(a, b)).isEqualTo(1);

    // O cliente A some por mais de 15 s e volta com o B dando sinal: novo episódio, na A.
    ageAll(a, Duration.ofSeconds(60));
    detectDisconnections.execute(Instant.now());
    assertThat(api.heartbeat(a, 0, true).statusCode()).isEqualTo(200);
    var returned = serverEvents(a.connectionId(), "simultaneous_connection");
    assertThat(returned).hasSize(1);
    assertThat(ApiHttpTest.json(returned.getFirst().get("dados_evento").toString()))
        .isEqualTo(ApiHttpTest.json("{\"other_connection_id\":\"" + b.connectionId() + "\"}"));
    assertThat(serverEvents(a.connectionId(), "participant_reconnected")).hasSize(1);
    assertThat(simultaneous(a, b)).isEqualTo(2);
    // Nenhuma ação automática: continua aprovada e a troca depende do professor (RN-08, RN-22).
    assertThat(participationStatus(a.participationId())).isEqualTo("confirmado");
    assertThat(connectionRow(b.connectionId()).get("troca_autorizada_por_id")).isNull();
  }

  @Test
  @DisplayName("CT-052 — sem sinal do cliente antigo, o pedido não alerta; a volta dele, sim")
  void ct052ClienteAntigoSemSinal() throws Exception {
    var session = startedSession();
    var participant = Participant.next();
    var a = api.enrollOn(session, participant, computerHash());
    api.approve(a);
    assertThat(api.heartbeat(a, 0, false).statusCode()).isEqualTo(200);

    // O computador A desligou: o pedido no B não é conexão simultânea.
    age(a.connectionId(), Duration.ofSeconds(60));
    var b = api.enrollOn(session, participant, computerHash());
    assertThat(simultaneous(a, b)).isZero();

    // O A volta enquanto o B dá sinal: alerta na A.
    assertThat(api.heartbeat(a, 0, true).statusCode()).isEqualTo(200);
    assertThat(serverEvents(a.connectionId(), "simultaneous_connection")).hasSize(1);
    assertThat(simultaneous(a, b)).isEqualTo(1);

    // Pendente em dois computadores não é monitorado: sem alerta (RN-06).
    var pending = Participant.next();
    var first = api.enrollOn(session, pending, computerHash());
    var second = api.enrollOn(session, pending, computerHash());
    assertThat(simultaneous(first, second)).isZero();
  }

  // ---------------------------------------------------------------- apoio

  private Session startedSession() throws Exception {
    var session = api.createSession(PRESET_NO_AI);
    api.start(session);
    return session;
  }

  private static Draft monitoringStarted() {
    return Draft.record("monitoring_started", Map.of());
  }

  private static Draft focus(String title) {
    return Draft.record("window_focus_changed", Map.of("window_title", title));
  }

  /** Recua só o último sinal da conexão. */
  private void age(String connectionId, Duration age) {
    jdbc.update(
        "UPDATE conexoes SET visto_por_ultimo_em = ? WHERE id = ?::uuid",
        Timestamp.from(Instant.now().minus(age)),
        connectionId);
  }

  /** Recua o último sinal, a aprovação e o início, para a detecção de presença (SPEC-014, Q-14). */
  private void ageAll(Enrolled enrolled, Duration age) {
    var past = Timestamp.from(Instant.now().minus(age));
    age(enrolled.connectionId(), age);
    jdbc.update(
        "UPDATE participacoes SET verificado_em = ? WHERE id = ?::uuid",
        past,
        enrolled.participationId());
    jdbc.update(
        "UPDATE sessoes_avaliacao SET iniciado_em = ? WHERE id ="
            + " (SELECT sessao_id FROM participacoes WHERE id = ?::uuid)",
        past,
        enrolled.participationId());
  }

  private JsonNode participation(Session session, String participationId) throws Exception {
    var response =
        api.send("GET", "/api/v1/sessions/" + session.id() + "/participations", professorA(), null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    for (var item : json(response)) {
      if (item.path("id").asString().equals(participationId)) {
        return item;
      }
    }
    throw new AssertionError("Participação não listada.");
  }

  private static JsonNode connection(JsonNode participation, String connectionId) {
    for (var item : participation.path("connections")) {
      if (item.path("id").asString().equals(connectionId)) {
        return item;
      }
    }
    throw new AssertionError("Conexão não listada.");
  }

  private Map<String, Object> connectionRow(String id) {
    return jdbc.queryForMap(
        "SELECT status_conexao::text AS status_conexao, encerrado_em, troca_autorizada_por_id"
            + " FROM conexoes WHERE id = ?::uuid",
        id);
  }

  private long participationsOf(Session session, Participant participant) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM participacoes p JOIN usuarios u ON u.id = p.participante_id"
            + " WHERE p.sessao_id = ?::uuid AND u.matricula = ?",
        Long.class,
        session.id(),
        participant.registration());
  }

  private long connectionsOf(String participationId) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM conexoes WHERE participacao_id = ?::uuid",
        Long.class,
        participationId);
  }

  private String participationStatus(String id) {
    return jdbc.queryForObject(
        "SELECT status_participacao::text FROM participacoes WHERE id = ?::uuid", String.class, id);
  }

  private String userIdOf(String registration) {
    return jdbc.queryForObject(
        "SELECT id::text FROM usuarios WHERE matricula = ?", String.class, registration);
  }

  private long clientEvents(String connectionId) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM eventos WHERE conexao_id = ?::uuid AND origem = 'cliente'",
        Long.class,
        connectionId);
  }

  private long simultaneous(Enrolled first, Enrolled second) {
    return serverEvents(first.connectionId(), "simultaneous_connection").size()
        + serverEvents(second.connectionId(), "simultaneous_connection").size();
  }

  private List<Map<String, Object>> serverEvents(String connectionId, String type) {
    return jdbc.queryForList(
        "SELECT origem::text AS origem, classificacao::text AS classificacao, numero_sequencia,"
            + " assinatura, ocorrido_em, dados_evento::text AS dados_evento FROM eventos"
            + " WHERE conexao_id = ?::uuid AND tipo_evento = ? ORDER BY recebido_em, ocorrido_em",
        connectionId,
        type);
  }

  private static String professorA() {
    return MonitoringApi.professorA();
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
