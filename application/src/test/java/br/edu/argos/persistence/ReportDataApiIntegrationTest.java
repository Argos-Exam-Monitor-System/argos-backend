package br.edu.argos.persistence;

import static br.edu.argos.persistence.RelationalFixtures.HASH;
import static br.edu.argos.persistence.RelationalFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;

import br.edu.argos.monitoring.api.ReportEventReader;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class ReportDataApiIntegrationTest {
  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  private static final String DATA_KEY = UUID.randomUUID().toString();
  private static final String RESERVATION_KEY = UUID.randomUUID().toString();
  private static final HttpClient CLIENT = HttpClient.newHttpClient();
  private static final String SESSIONS = "/api/v1/internal/sessions/";

  @LocalServerPort private int port;
  @Autowired private JdbcTemplate jdbc;
  @MockitoSpyBean private ReportEventReader events;

  private RelationalFixtures fixtures;
  private UUID session;
  private UUID teacher;
  private UUID user;
  private UUID participation;
  private UUID secondParticipant;
  private UUID firstConnection;
  private UUID secondConnection;
  private UUID firstComputer;
  private UUID secondComputer;

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    registry.add(ApiHttpTest.EVENT_CONSUMER_STARTUP_PROPERTY, () -> "false");
    registry.add("ARGOS_REPORT_DATA_API_KEY", () -> DATA_KEY);
    registry.add("ARGOS_REPORT_RESERVATION_API_KEY", () -> RESERVATION_KEY);
  }

  @BeforeEach
  void seedSession() {
    fixtures = new RelationalFixtures(jdbc);
    teacher = fixtures.user();
    session = finishedSession();
    user =
        fixtures.user(
            UUID.randomUUID().toString(), UUID.randomUUID().toString().substring(0, 20), null);
    participation = fixtures.participation(session, user);
    secondParticipant = fixtures.participation(session, fixtures.user());
    jdbc.update(
        """
        UPDATE participacoes SET status_participacao = 'encerrado', ingresso_tardio = true,
            encerrado_em = ? WHERE id = ?
        """,
        NOW.plusMinutes(55),
        participation);
    firstComputer = fixtures.computer();
    secondComputer = fixtures.computer();
    firstConnection = fixtures.connection(participation, firstComputer);
    secondConnection = fixtures.connection(participation, secondComputer);
    jdbc.update(
        """
        UPDATE conexoes SET status_conexao = 'encerrada', ingressado_em = ?, encerrado_em = ?
        WHERE id = ?
        """,
        NOW.plusMinutes(5),
        NOW.plusMinutes(19),
        firstConnection);
    jdbc.update(
        """
        UPDATE conexoes SET status_conexao = 'encerrada', ingressado_em = ?, encerrado_em = ?
        WHERE id = ?
        """,
        NOW.plusMinutes(20),
        NOW.plusMinutes(54),
        secondConnection);
  }

  @Test
  void generalReturnsSessionAndConnectionHistoryWithOnlyScopedAlerts() throws Exception {
    var alert = addEvent(firstConnection, 3L, "alerta", 10, 11);
    var print = addEvidence(alert, "recebida_com_atraso");
    addEvent(secondConnection, 4L, "registro", 25, 26);
    var other = fixtures.participation(finishedSession(), fixtures.user());
    addEvent(fixtures.connection(other, fixtures.computer()), 1L, "alerta", 10, 11);

    var result = get(general(session), 200);
    assertThat(result.has("timeline")).isFalse();
    var details = result.path("session");
    assertThat(details.path("id").asString()).isEqualTo(session.toString());
    assertThat(details.path("teacher").path("id").asString()).isEqualTo(teacher.toString());
    assertThat(details.path("title").asString()).isEqualTo("Avaliação exemplo");
    assertThat(details.path("class_group").asString()).isEqualTo("Turma exemplo");
    assertThat(details.path("started_at").asString())
        .isEqualTo(NOW.plusMinutes(1).toInstant().toString());
    assertThat(details.path("ended_at").asString())
        .isEqualTo(NOW.plusHours(1).toInstant().toString());
    assertThat(details.path("deadline").asString())
        .isEqualTo(NOW.plusHours(2).toInstant().toString());
    assertThat(details.path("closure_type").asString()).isEqualTo("teacher");

    var participants = result.path("participants");
    assertThat(participants).hasSize(2);
    var individual = element(participants, "participation_id", participation);
    assertThat(individual.path("participant_id").asString()).isEqualTo(user.toString());
    assertThat(individual.path("name").asString()).isEqualTo("Usuário Exemplo");
    assertThat(individual.path("registration").asString()).isNotBlank();
    assertThat(individual.path("status").asString()).isEqualTo("ended");
    assertThat(individual.path("late_entry").asBoolean()).isTrue();
    assertThat(individual.path("joined_at").asString())
        .isEqualTo(NOW.plusMinutes(5).toInstant().toString());
    assertThat(individual.path("left_at").asString())
        .isEqualTo(NOW.plusMinutes(55).toInstant().toString());
    var computers = individual.path("computers");
    assertThat(computers).hasSize(2);
    assertThat(computers.get(0).path("computer_id").asString()).isEqualTo(firstComputer.toString());
    assertThat(computers.get(0).path("connection_id").asString())
        .isEqualTo(firstConnection.toString());
    assertThat(computers.get(0).path("ended_at").asString())
        .isEqualTo(NOW.plusMinutes(19).toInstant().toString());
    assertThat(computers.get(1).path("computer_id").asString())
        .isEqualTo(secondComputer.toString());
    assertThat(computers.get(1).path("connection_id").asString())
        .isEqualTo(secondConnection.toString());
    assertThat(computers.get(1).path("hostname").asString()).isEqualTo("host-exemplo");
    var noConnections = element(participants, "participation_id", secondParticipant);
    assertThat(noConnections.path("computers").isEmpty()).isTrue();
    assertThat(noConnections.has("joined_at")).isFalse();
    assertThat(noConnections.has("left_at")).isFalse();

    assertThat(result.path("alerts")).hasSize(1);
    var returned = element(result.path("alerts"), "event_id", alert);
    assertThat(returned.path("origin").asString()).isEqualTo("client");
    assertThat(returned.path("blacklist_item").asString()).isEqualTo("Aplicativo exemplo");
    assertThat(returned.path("reviewed_by").asString()).isEqualTo(teacher.toString());
    assertThat(returned.path("reviewed_at").asString())
        .isEqualTo(NOW.plusMinutes(59).toInstant().toString());
    assertThat(returned.path("evidence").path("status").asString()).isEqualTo("received_late");
    assertThat(returned.path("evidence").path("storage_key").asString()).isEqualTo(key(print));
    assertThat(returned.path("evidence").path("sha256").asString()).isEqualTo(HASH);
  }

  @Test
  void individualOrdersByOccurrenceThenUsesSequenceWithinTheSameConnection() throws Exception {
    var lateReceipt = addEvent(firstConnection, 1L, "registro", 9, 45);
    var sequenceThree = addEvent(firstConnection, 3L, "alerta", 10, 11);
    var sequenceTwo = addEvent(firstConnection, 2L, "registro", 10, 14);
    var server = addEvent(firstConnection, null, "alerta", 10, 12);
    var nextConnection = addEvent(secondConnection, 1L, "registro", 25, 26);
    var print = addEvidence(sequenceThree, "pendente");
    addEvent(fixtures.connection(secondParticipant, fixtures.computer()), 1L, "alerta", 10, 11);

    var report = get(individual(session, participation), 200);
    assertThat(report.path("participant").path("participation_id").asString())
        .isEqualTo(participation.toString());
    assertThat(report.path("timeline"))
        .extracting(event -> event.path("event_id").asString())
        .containsExactly(
            lateReceipt.toString(),
            sequenceTwo.toString(),
            sequenceThree.toString(),
            server.toString(),
            nextConnection.toString());
    assertThat(report.path("alerts"))
        .extracting(event -> event.path("event_id").asString())
        .containsExactly(sequenceThree.toString(), server.toString());
    var event = element(report.path("timeline"), "event_id", sequenceThree);
    assertThat(event.path("classification").asString()).isEqualTo("alert");
    assertThat(event.path("data").path("name").asString()).isEqualTo("sintetico.exe");
    assertThat(event.path("evidence").path("evidence_id").asString()).isEqualTo(print.toString());
    assertThat(event.path("evidence").path("status").asString()).isEqualTo("pending");
    assertThat(event.path("evidence")).isEqualTo(report.path("alerts").get(0).path("evidence"));
    assertThat(report.path("alerts").get(1).path("origin").asString()).isEqualTo("server");
    assertThat(report.path("alerts").get(1).has("evidence")).isFalse();
  }

  @Test
  void rejectsMissingOrCrossSessionIdsBeforeQueryingEvents() throws Exception {
    var otherSession = finishedSession();
    var otherParticipation = fixtures.participation(otherSession, fixtures.user());
    for (String path :
        List.of(
            general(UUID.randomUUID()),
            individual(session, UUID.randomUUID()),
            individual(session, otherParticipation),
            individual(UUID.randomUUID(), participation))) {
      assertThat(get(path, 404).path("type").asString()).isEqualTo("urn:argos:problem:not-found");
    }
    verifyNoInteractions(events);
  }

  @Test
  void returnsEmptyCollectionsForAnEmptySessionAndParticipation() throws Exception {
    var empty = get(general(finishedSession()), 200);
    assertThat(empty.path("participants").isArray()).isTrue();
    assertThat(empty.path("participants").isEmpty()).isTrue();
    assertThat(empty.path("alerts").isArray()).isTrue();
    assertThat(empty.path("alerts").isEmpty()).isTrue();
    var individual = get(individual(session, secondParticipant), 200);
    assertThat(individual.path("timeline").isArray()).isTrue();
    assertThat(individual.path("timeline").isEmpty()).isTrue();
  }

  @Test
  void ct118AndNfr02UseOnlyTheDataKeyOnTheTwoGets() throws Exception {
    var jwt =
        FakeIssuer.shared().accessToken(UUID.randomUUID().toString(), "90000009", "professor");
    for (String path : List.of(general(session), individual(session, participation))) {
      var missing = send("GET", path, null, null);
      assertThat(missing.statusCode()).isEqualTo(401);
      assertThat(missing.headers().firstValue("WWW-Authenticate")).hasValue("ApiKey");
      assertThat(send("GET", path, UUID.randomUUID().toString(), null).statusCode()).isEqualTo(401);
      assertThat(send("GET", path, RESERVATION_KEY, null).statusCode()).isEqualTo(401);
      assertThat(send("GET", path, null, jwt).statusCode()).isEqualTo(401);
      assertThat(send("GET", path, DATA_KEY, jwt).statusCode()).isEqualTo(200);
      assertThat(send("POST", path, DATA_KEY, null).statusCode()).isEqualTo(403);
    }
    assertThat(send("GET", "/api/v1/catalog", DATA_KEY, null).statusCode()).isEqualTo(401);
    assertThat(send("GET", "/.well-known/openid-configuration", DATA_KEY, null).statusCode())
        .isEqualTo(403);
    assertThat(
            send(
                    "POST",
                    "/api/v1/internal/reports/"
                        + UUID.randomUUID()
                        + "/generation-reservation/acquire",
                    DATA_KEY,
                    null)
                .statusCode())
        .isEqualTo(401);
  }

  private UUID finishedSession() {
    var id =
        fixtures.session(
            teacher, fixtures.preset(), "criada", UUID.randomUUID().toString(), NOW.plusHours(2));
    jdbc.update(
        """
        UPDATE sessoes_avaliacao SET status = 'finalizada', tipo_encerramento = 'professor',
            iniciado_em = ?, finalizado_em = ? WHERE id = ?
        """,
        NOW.plusMinutes(1),
        NOW.plusHours(1),
        id);
    return id;
  }

  private UUID addEvent(
      UUID connection, Long sequence, String classification, int at, int received) {
    var id = UUID.randomUUID();
    var server = sequence == null;
    fixtures.event(id, connection, server ? "servidor" : "cliente", sequence, server ? null : HASH);
    jdbc.update(
        """
        UPDATE eventos SET classificacao = ?::tipo_classificacao_evento, tipo_evento = ?,
            item_blacklist = ?, dados_evento = ?::json, ocorrido_em = ?, recebido_em = ?,
            analisado_em = ?, analisado_por_id = ? WHERE id = ?
        """,
        classification,
        server ? "windows_user_mismatch" : "process_started",
        server ? null : "Aplicativo exemplo",
        "{\"name\":\"sintetico.exe\"}",
        NOW.plusMinutes(at),
        NOW.plusMinutes(received),
        NOW.plusMinutes(59),
        teacher,
        id);
    return id;
  }

  private UUID addEvidence(UUID event, String status) {
    var id = fixtures.evidence(event, HASH);
    jdbc.update(
        "UPDATE evidencias SET storage_key = ?, status_evidencia = ?::status_evidencia WHERE id = ?",
        key(id),
        status,
        id);
    return id;
  }

  private String key(UUID evidence) {
    return "sessoes/" + session + "/" + participation + "/" + evidence + ".jpg";
  }

  private JsonNode get(String path, int status) throws Exception {
    var response = send("GET", path, DATA_KEY, null);
    assertThat(response.statusCode()).as(path).isEqualTo(status);
    return ApiHttpTest.json(response.body());
  }

  private HttpResponse<String> send(String method, String path, String key, String jwt)
      throws Exception {
    var request =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(10))
            .method(method, HttpRequest.BodyPublishers.noBody());
    if (key != null) {
      request.header("X-API-Key", key);
    }
    if (jwt != null) {
      request.header("Authorization", "Bearer " + jwt);
    }
    return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private static String general(UUID session) {
    return SESSIONS + session + "/report-data";
  }

  private static String individual(UUID session, UUID participation) {
    return SESSIONS + session + "/participations/" + participation + "/report-data";
  }

  private static JsonNode element(JsonNode array, String field, UUID id) {
    return array.values().stream()
        .filter(item -> item.path(field).asString().equals(id.toString()))
        .findFirst()
        .orElseThrow();
  }
}
