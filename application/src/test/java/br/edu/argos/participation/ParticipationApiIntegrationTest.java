package br.edu.argos.participation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import br.edu.argos.participation.api.IngressoSolicitado;
import br.edu.argos.participation.api.ParticipanteAprovado;
import br.edu.argos.participation.api.ParticipanteRecusado;
import br.edu.argos.participation.api.ParticipanteSaiu;
import br.edu.argos.sessions.usecases.CloseExpiredSessionsUseCase;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestDatabase;
import br.edu.argos.support.TestUsers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;

/**
 * Casos oficiais da T14 (SPEC-013, seção 9) com a aplicação completa: PostgreSQL 16.6 via
 * Testcontainers, V1 a V3 pelo Flyway, servidor HTTP real e tokens do emissor OIDC falso. Os dados
 * são sintéticos: participantes, matrículas, computadores e situação inicial inventados. Cada teste
 * cria a própria sessão. A tarefa do horário-limite roda de hora em hora neste teste; o caso do
 * encerramento automático chama o caso de uso.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
@Import(ParticipationApiIntegrationTest.PublishedEvents.class)
class ParticipationApiIntegrationTest {

  @Container static final TestDatabase POSTGRES = new TestDatabase();

  static final String SYSTEM_PRESET_NO_AI = "ca7a1060-0000-4000-8000-000000000901";

  /** Situação inicial com extensão de IA e programa da blacklist (CT-026). */
  static final String AI_INITIAL_STATE =
      """
      {"programs":[{"name":"ChatGPT.exe","path":"C:\\\\Exemplo\\\\ChatGPT.exe",
         "original_name":"ChatGPT.exe","signer":"Assinante Exemplo"},
        {"name":"Code.exe"}],
       "browser_extensions":[{"browser":"chrome","id":"aaaabbbbccccddddeeeeffffgggghhhh",
         "name":"Assistente de IA Exemplo"}],
       "vscode_extensions":[{"id":"publisher.ia-exemplo","name":"IA Exemplo"}],
       "monitors":[{"id":"DISPLAY1","primary":true,"width":1920,"height":1080}],
       "network":{"interfaces":[{"name":"Ethernet","type":"ethernet","connected":true}]},
       "proxy":{"enabled":false}}
      """;

  static final String EMPTY_INITIAL_STATE =
      """
      {"programs":[],"browser_extensions":[],"vscode_extensions":[],"monitors":[],
       "network":{"interfaces":[]},"proxy":{"enabled":false}}
      """;

  private static final HttpClient CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private static final AtomicInteger REGISTRATIONS = new AtomicInteger(91_000_000);

  @LocalServerPort private int port;

  @Autowired private JdbcTemplate jdbc;
  @Autowired private PublishedEvents published;
  @Autowired private CloseExpiredSessionsUseCase closeExpired;

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add("argos.sessions.deadline-check-interval", () -> "PT1H");
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    registry.add(ApiHttpTest.EVENT_CONSUMER_STARTUP_PROPERTY, () -> "false");
    registry.add("argos.participation.presence-initial-delay", () -> "PT1H");
  }

  /** Ouvinte de teste: guarda os eventos internos publicados pela participação. */
  @TestConfiguration(proxyBeanMethods = false)
  static class PublishedEvents {

    final List<Object> events = new CopyOnWriteArrayList<>();

    @Bean
    PublishedEventsListener publishedEventsListener() {
      return new PublishedEventsListener(events);
    }

    <T> List<T> of(Class<T> type, String participationId) {
      return events.stream()
          .filter(type::isInstance)
          .map(type::cast)
          .filter(event -> participationOf(event).equals(participationId))
          .toList();
    }

    private static String participationOf(Object event) {
      return switch (event) {
        case IngressoSolicitado requested -> requested.participationId().toString();
        case ParticipanteAprovado approved -> approved.participationId().toString();
        case ParticipanteRecusado rejected -> rejected.participationId().toString();
        case ParticipanteSaiu left -> left.participationId().toString();
        default -> "";
      };
    }
  }

  record PublishedEventsListener(List<Object> events) {

    @EventListener
    void on(IngressoSolicitado event) {
      events.add(event);
    }

    @EventListener
    void on(ParticipanteAprovado event) {
      events.add(event);
    }

    @EventListener
    void on(ParticipanteRecusado event) {
      events.add(event);
    }

    @EventListener
    void on(ParticipanteSaiu event) {
      events.add(event);
    }
  }

  /** Participante sintético com {@code sub}, matrícula e nome próprios. */
  record Participant(String subject, String registration, String name) {

    static Participant next() {
      var registration = String.valueOf(REGISTRATIONS.incrementAndGet());
      return new Participant(
          UUID.randomUUID().toString(), registration, "Participante " + registration);
    }

    String token() {
      return ParticipationApiIntegrationTest.token(subject, registration, name, "participante");
    }
  }

  record Session(String id, String code) {}

  // ---------------------------------------------------------------- CT-004, TRN-02

  @Test
  @DisplayName("CT-004 e TRN-02 — sem autenticação ou com outro papel, o ingresso não acontece")
  void ct004IngressoSemAutenticacao() throws Exception {
    var session = createSession();

    var anonymous = send("POST", "/api/v1/enrollments", null, enrollBody(session.code()));
    var teacher = send("POST", "/api/v1/enrollments", professorA(), enrollBody(session.code()));

    assertThat(anonymous.statusCode()).isEqualTo(401);
    assertThat(teacher.statusCode()).isEqualTo(403);
    assertThat(participationCount(session.id())).isZero();
  }

  // ---------------------------------------------------------------- CT-024, CT-005, CT-007

  @Test
  @DisplayName("CT-024, CT-005 e CT-007 — pedido válido fica pendente, com identidade e computador")
  void ct024IngressoComCodigoValido() throws Exception {
    var session = createSession();
    var participant = Participant.next();
    var hash = computerHash();
    var notice = Instant.now().minusSeconds(30).truncatedTo(ChronoUnit.SECONDS);

    var response =
        send(
            "POST",
            "/api/v1/enrollments",
            participant.token(),
            enrollBody(
                session.code(),
                notice,
                hash,
                "LAB01-PC07",
                participant.registration(),
                EMPTY_INITIAL_STATE));

    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    var body = json(response);
    assertThat(body.path("status").asString()).isEqualTo("pending");
    var participationId = body.path("participation_id").asString();
    var connectionId = body.path("connection_id").asString();

    // CT-005: a participação é do usuário do token (RF-04).
    var row = participationRow(participationId);
    assertThat(row.get("status_participacao")).isEqualTo("pendente");
    assertThat(row.get("sessao_id").toString()).isEqualTo(session.id());
    assertThat(row.get("participante_id")).isEqualTo(userId(participant.subject()));
    assertThat(((Timestamp) row.get("aviso_aceito_em")).toInstant()).isEqualTo(notice);
    assertThat(row.get("ingresso_tardio")).isEqualTo(false);
    assertThat(
            jdbc.queryForObject(
                "SELECT matricula FROM usuarios WHERE identity_subject = ?",
                String.class,
                participant.subject()))
        .isEqualTo(participant.registration());

    // CT-007: computador identificado pelo hash e ligado à participação (RF-06).
    var connection = connectionRow(connectionId);
    assertThat(connection.get("participacao_id").toString()).isEqualTo(participationId);
    assertThat(connection.get("computador_id")).isEqualTo(computerId(hash));
    assertThat(connection.get("status_conexao")).isEqualTo("online");
    assertThat(connection.get("conta_so_divergente")).isEqualTo(false);
    assertThat(connection.get("encerrado_em")).isNull();

    var requested = published.of(IngressoSolicitado.class, participationId);
    assertThat(requested).hasSize(1);
    assertThat(requested.getFirst().reopened()).isFalse();
    assertThat(requested.getFirst().lateEntry()).isFalse();
  }

  // ---------------------------------------------------------------- CT-025

  @Test
  @DisplayName(
      "CT-025 — código inexistente e código de sessão finalizada: 422 com a mesma resposta")
  void ct025IngressoComCodigoInvalido() throws Exception {
    var finished = createSession();
    assertThat(send("POST", sessionPath(finished, "/end"), professorA(), null).statusCode())
        .isEqualTo(200);
    var participant = Participant.next();

    var unknown = send("POST", "/api/v1/enrollments", participant.token(), enrollBody("ZZZZZZ"));
    var ended =
        send("POST", "/api/v1/enrollments", participant.token(), enrollBody(finished.code()));

    assertThat(unknown.statusCode()).isEqualTo(422);
    assertThat(ended.statusCode()).isEqualTo(422);
    assertThat(json(unknown)).isEqualTo(json(ended));
    assertThat(json(unknown).path("errors").get(0).path("field").asString()).isEqualTo("code");
    assertThat(json(unknown).path("errors").get(0).path("message").asString())
        .isEqualTo("Código de ingresso inválido.");
    assertThat(unknown.body()).doesNotContain("ZZZZZZ");
    assertThat(ended.body()).doesNotContain(finished.code());
    assertThat(participationCount(finished.id())).isZero();
  }

  // ---------------------------------------------------------------- CT-014, CT-015

  @Test
  @DisplayName("CT-014 e CT-015 — código normalizado no ingresso; depois da troca, só o novo vale")
  void ct014Ct015CodigoNoIngresso() throws Exception {
    var session = createSession();
    var typed = " " + session.code().toLowerCase() + " ";

    var first = send("POST", "/api/v1/enrollments", Participant.next().token(), enrollBody(typed));
    var newCode =
        json(send("POST", sessionPath(session, "/code"), professorA(), null))
            .path("code")
            .asString();
    var oldCode =
        send("POST", "/api/v1/enrollments", Participant.next().token(), enrollBody(session.code()));
    var withNewCode =
        send("POST", "/api/v1/enrollments", Participant.next().token(), enrollBody(newCode));

    assertThat(first.statusCode()).as(first.body()).isEqualTo(201);
    assertThat(oldCode.statusCode()).isEqualTo(422);
    assertThat(withNewCode.statusCode()).as(withNewCode.body()).isEqualTo(201);
  }

  // ---------------------------------------------------------------- CT-006

  @Test
  @DisplayName("CT-006 — usuário do Windows diferente do SUAP gera um alerta do servidor no pedido")
  void ct006UsuarioDoWindowsDiferente() throws Exception {
    var session = createSession();
    var divergent = Participant.next();
    var matching = Participant.next();
    var hash = computerHash();

    var first = enroll(session, divergent, hash, "LAB\\outro.aluno");
    // Repetição do pedido no mesmo computador: o alerta não se repete (SPEC-013, Q-16).
    var repeated = enroll(session, divergent, hash, "LAB\\outro.aluno");
    // Domínio, UPN e maiúsculas não contam como divergência (Q-05).
    var sameUser =
        enroll(session, matching, computerHash(), "LAB\\" + matching.registration() + "@LAB.LOCAL");

    assertThat(repeated.path("connection_id")).isEqualTo(first.path("connection_id"));
    var divergentConnection = first.path("connection_id").asString();
    assertThat(connectionRow(divergentConnection).get("conta_so_divergente")).isEqualTo(true);
    var alerts = serverEvents(divergentConnection, "windows_user_mismatch");
    assertThat(alerts).hasSize(1);
    var alert = alerts.getFirst();
    assertThat(alert.get("origem")).isEqualTo("servidor");
    assertThat(alert.get("classificacao")).isEqualTo("alerta");
    assertThat(alert.get("numero_sequencia")).isNull();
    assertThat(alert.get("assinatura")).isNull();
    assertThat(ApiHttpTest.json(alert.get("dados_evento").toString()))
        .isEqualTo(ApiHttpTest.json("{\"windows_user\":\"LAB\\\\outro.aluno\"}"));

    var matchingConnection = sameUser.path("connection_id").asString();
    assertThat(connectionRow(matchingConnection).get("conta_so_divergente")).isEqualTo(false);
    assertThat(serverEvents(matchingConnection, "windows_user_mismatch")).isEmpty();

    // A dashboard vê a divergência na conexão (RN-05A).
    var list = participations(session, professorA());
    assertThat(
            byId(list, first.path("participation_id").asString())
                .path("connections")
                .get(0)
                .path("windows_user_mismatch")
                .asBoolean())
        .isTrue();
  }

  // ---------------------------------------------------------------- CT-026

  @Test
  @DisplayName("CT-026 — professor vê participante, computador e situação inicial antes de aprovar")
  void ct026SituacaoInicialDoAmbiente() throws Exception {
    var session = createSession();
    var participant = Participant.next();
    var hash = computerHash();
    var enrolled =
        json(
            send(
                "POST",
                "/api/v1/enrollments",
                participant.token(),
                enrollBody(
                    session.code(),
                    Instant.now().truncatedTo(ChronoUnit.SECONDS),
                    hash,
                    "LAB02-PC11",
                    participant.registration(),
                    AI_INITIAL_STATE)));

    var response = send("GET", sessionPath(session, "/participations"), professorA(), null);

    assertThat(response.statusCode()).isEqualTo(200);
    var list = json(response);
    assertThat(list).hasSize(1);
    var participation = list.get(0);
    assertThat(participation.path("id").asString())
        .isEqualTo(enrolled.path("participation_id").asString());
    assertThat(participation.path("status").asString()).isEqualTo("pending");
    assertThat(participation.path("participant").path("registration").asString())
        .isEqualTo(participant.registration());
    assertThat(participation.path("participant").path("name").asString())
        .isEqualTo(participant.name());
    var connection = participation.path("connections").get(0);
    assertThat(connection.path("computer").path("hostname").asString()).isEqualTo("LAB02-PC11");
    assertThat(connection.path("computer").path("id").asString())
        .isEqualTo(computerId(hash).toString());
    var state = connection.path("initial_state");
    assertThat(state.path("programs").get(0).path("name").asString()).isEqualTo("ChatGPT.exe");
    assertThat(state.path("programs").get(0).path("path").asString())
        .isEqualTo("C:\\Exemplo\\ChatGPT.exe");
    assertThat(state.path("browser_extensions").get(0).path("name").asString())
        .isEqualTo("Assistente de IA Exemplo");
    assertThat(state.path("vscode_extensions").get(0).path("id").asString())
        .isEqualTo("publisher.ia-exemplo");
    assertThat(state.path("monitors").get(0).path("width").asInt()).isEqualTo(1920);
    assertThat(state.path("proxy").path("enabled").asBoolean()).isFalse();

    // Coordenador consulta; professor que não é dono não vê; sessão inexistente, 404.
    assertThat(
            send("GET", sessionPath(session, "/participations"), coordinator(), null).statusCode())
        .isEqualTo(200);
    assertThat(
            send("GET", sessionPath(session, "/participations"), professorB(), null).statusCode())
        .isEqualTo(403);
    assertThat(
            send(
                    "GET",
                    "/api/v1/sessions/" + UUID.randomUUID() + "/participations",
                    professorA(),
                    null)
                .statusCode())
        .isEqualTo(404);
  }

  // ---------------------------------------------------------------- CT-027, TRN-04

  @Test
  @DisplayName("CT-027 e TRN-04 — professor dono aprova o pedido pendente")
  void ct027AprovarParticipante() throws Exception {
    var session = createSession();
    var enrolled = enroll(session, Participant.next());
    var id = enrolled.path("participation_id").asString();

    var response = send("POST", "/api/v1/participations/" + id + "/approve", professorA(), null);

    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    var body = json(response);
    assertThat(body.path("status").asString()).isEqualTo("approved");
    assertThat(body.path("verified_by").asString())
        .isEqualTo(userId(TestUsers.PROFESSOR_A).toString());
    assertThat(body.path("verified_at").isMissingNode()).isFalse();
    assertThat(participationRow(id).get("status_participacao")).isEqualTo("confirmado");
    var approved = published.of(ParticipanteAprovado.class, id);
    assertThat(approved).hasSize(1);
    assertThat(approved.getFirst().connectionId().toString())
        .isEqualTo(enrolled.path("connection_id").asString());
    assertThat(approved.getFirst().lateEntry()).isFalse();

    // Só pendente pode ser aprovada.
    assertThat(
            send("POST", "/api/v1/participations/" + id + "/approve", professorA(), null)
                .statusCode())
        .isEqualTo(409);
    assertThat(published.of(ParticipanteAprovado.class, id)).hasSize(1);
  }

  // ---------------------------------------------------------------- CT-028

  @Test
  @DisplayName("CT-028 — professor dono recusa o pedido; a conexão do pedido é encerrada")
  void ct028RecusarParticipante() throws Exception {
    var session = createSession();
    var enrolled = enroll(session, Participant.next());
    var id = enrolled.path("participation_id").asString();

    var response = send("POST", "/api/v1/participations/" + id + "/reject", professorA(), null);

    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    assertThat(json(response).path("status").asString()).isEqualTo("rejected");
    assertThat(json(response).path("connections").get(0).path("status").asString())
        .isEqualTo("closed");
    assertThat(participationRow(id).get("status_participacao")).isEqualTo("rejeitado");
    var connection = connectionRow(enrolled.path("connection_id").asString());
    assertThat(connection.get("status_conexao")).isEqualTo("encerrada");
    assertThat(connection.get("encerrado_em")).isNotNull();
    assertThat(published.of(ParticipanteRecusado.class, id)).hasSize(1);
    assertThat(
            send("POST", "/api/v1/participations/" + id + "/reject", professorA(), null)
                .statusCode())
        .isEqualTo(409);
  }

  // ---------------------------------------------------------------- CT-029

  @Test
  @DisplayName("CT-029 — ingresso depois do início, aprovado pelo professor")
  void ct029IngressoAposOInicio() throws Exception {
    var session = createSession();
    assertThat(send("POST", sessionPath(session, "/start"), professorA(), null).statusCode())
        .isEqualTo(200);
    var enrolled = enroll(session, Participant.next());
    var id = enrolled.path("participation_id").asString();
    assertThat(participationRow(id).get("ingresso_tardio")).isEqualTo(true);

    var response = send("POST", "/api/v1/participations/" + id + "/approve", professorA(), null);

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(json(response).path("late_entry").asBoolean()).isTrue();
    assertThat(published.of(IngressoSolicitado.class, id).getFirst().lateEntry()).isTrue();
    var approved = published.of(ParticipanteAprovado.class, id);
    assertThat(approved).hasSize(1);
    assertThat(approved.getFirst().lateEntry()).isTrue();
  }

  // ---------------------------------------------------------------- CT-092

  @Test
  @DisplayName("CT-092 (parte) — coordenador e outro professor não aprovam nem recusam")
  void ct092CoordenadorNaoConduzSessaoDeOutroProfessor() throws Exception {
    var session = createSession();
    var id = enroll(session, Participant.next()).path("participation_id").asString();

    for (var token : List.of(coordinator(), professorB())) {
      for (var action : List.of("/approve", "/reject")) {
        var response = send("POST", "/api/v1/participations/" + id + action, token, null);
        assertThat(response.statusCode()).as(action).isEqualTo(403);
      }
    }

    assertThat(participationRow(id).get("status_participacao")).isEqualTo("pendente");
    assertThat(
            send(
                    "POST",
                    "/api/v1/participations/" + UUID.randomUUID() + "/approve",
                    professorA(),
                    null)
                .statusCode())
        .isEqualTo(404);
  }

  // ---------------------------------------------------------------- CT-108, DER-004

  @Test
  @DisplayName("CT-108 e DER-004 — recusado pede de novo: a mesma participação volta a pendente")
  void ct108RecusadoPedeIngressoDeNovo() throws Exception {
    var session = createSession();
    var participant = Participant.next();
    var hash = computerHash();
    var first = enroll(session, participant, hash, participant.registration());
    var id = first.path("participation_id").asString();
    assertThat(
            send("POST", "/api/v1/participations/" + id + "/reject", professorA(), null)
                .statusCode())
        .isEqualTo(200);

    var again = enroll(session, participant, hash, participant.registration());

    assertThat(again.path("participation_id").asString()).isEqualTo(id);
    assertThat(again.path("status").asString()).isEqualTo("pending");
    assertThat(again.path("connection_id")).isNotEqualTo(first.path("connection_id"));
    var row = participationRow(id);
    assertThat(row.get("status_participacao")).isEqualTo("pendente");
    assertThat(row.get("verificado_por_id")).isNull();
    assertThat(row.get("verificado_em")).isNull();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM participacoes WHERE sessao_id = ?::uuid AND participante_id = ?",
                Integer.class,
                session.id(),
                userId(participant.subject())))
        .isEqualTo(1);
    // A recusa anterior continua publicada para a auditoria (T52) e na história das conexões.
    assertThat(published.of(ParticipanteRecusado.class, id)).hasSize(1);
    var requested = published.of(IngressoSolicitado.class, id);
    assertThat(requested).hasSize(2);
    assertThat(requested.getLast().reopened()).isTrue();
    var connections = byId(participations(session, professorA()), id).path("connections");
    assertThat(connections).hasSize(2);
    assertThat(connections.get(0).path("status").asString()).isEqualTo("closed");
    assertThat(connections.get(1).path("status").asString()).isEqualTo("online");
  }

  // ---------------------------------------------------------------- Q-06

  @Test
  @DisplayName(
      "Q-06 — novo pedido: pendente em outro computador troca a conexão; aprovado pede a troca")
  void novoPedidoConformeOEstado() throws Exception {
    var session = createSession();
    var participant = Participant.next();
    var first = enroll(session, participant, computerHash(), participant.registration());
    var id = first.path("participation_id").asString();

    var moved = enroll(session, participant, computerHash(), participant.registration());

    assertThat(moved.path("participation_id").asString()).isEqualTo(id);
    assertThat(moved.path("connection_id")).isNotEqualTo(first.path("connection_id"));
    assertThat(connectionRow(first.path("connection_id").asString()).get("status_conexao"))
        .isEqualTo("encerrada");

    assertThat(
            send("POST", "/api/v1/participations/" + id + "/approve", professorA(), null)
                .statusCode())
        .isEqualTo(200);
    // Em outro computador, a participação aprovada pede a troca (T54, SPEC-028): 201 e pendente.
    var afterApproval =
        send("POST", "/api/v1/enrollments", participant.token(), enrollBody(session.code()));
    assertThat(afterApproval.statusCode()).as(afterApproval.body()).isEqualTo(201);
    var swap = json(afterApproval);
    assertThat(swap.path("participation_id").asString()).isEqualTo(id);
    assertThat(swap.path("status").asString()).isEqualTo("pending");
    assertThat(participationRow(id).get("status_participacao")).isEqualTo("confirmado");
  }

  // ---------------------------------------------------------------- CT-079

  @Test
  @DisplayName("CT-079 — saída voluntária encerra participação e conexão, sem alerta de desconexão")
  void ct079FimDaParticipacao() throws Exception {
    var session = createSession();
    var participant = Participant.next();
    var hash = computerHash();
    var enrolled = enroll(session, participant, hash, participant.registration());
    var id = enrolled.path("participation_id").asString();
    var connectionId = enrolled.path("connection_id").asString();
    var leavePath = "/api/v1/participations/" + id + "/leave";

    // Só a participação aprovada pode sair.
    assertThat(send("POST", leavePath, participant.token(), null).statusCode()).isEqualTo(409);
    assertThat(
            send("POST", "/api/v1/participations/" + id + "/approve", professorA(), null)
                .statusCode())
        .isEqualTo(200);
    // Outro participante não encerra a participação alheia.
    var other = Participant.next();
    enroll(session, other);
    assertThat(send("POST", leavePath, other.token(), null).statusCode()).isEqualTo(403);

    var response = send("POST", leavePath, participant.token(), null);

    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    assertThat(json(response).path("status").asString()).isEqualTo("ended");
    var row = participationRow(id);
    assertThat(row.get("status_participacao")).isEqualTo("encerrado");
    assertThat(row.get("encerrado_em")).isNotNull();
    var connection = connectionRow(connectionId);
    assertThat(connection.get("status_conexao")).isEqualTo("encerrada");
    assertThat(connection.get("encerrado_em")).isEqualTo(row.get("encerrado_em"));
    var left = serverEvents(connectionId, "participant_left");
    assertThat(left).hasSize(1);
    assertThat(left.getFirst().get("origem")).isEqualTo("servidor");
    assertThat(left.getFirst().get("classificacao")).isEqualTo("registro");
    assertThat(serverEvents(connectionId, "participant_disconnected")).isEmpty();
    assertThat(published.of(ParticipanteSaiu.class, id)).hasSize(1);
    assertThat(send("POST", leavePath, participant.token(), null).statusCode()).isEqualTo(409);

    // Para voltar, o aluno pede ingresso de novo.
    var again = enroll(session, participant, hash, participant.registration());
    assertThat(again.path("participation_id").asString()).isEqualTo(id);
    assertThat(again.path("status").asString()).isEqualTo("pending");
    assertThat(participationRow(id).get("encerrado_em")).isNull();
  }

  @Test
  void professorRetiraParticipanteEFechaInclusiveTrocaPendente() throws Exception {
    var session = createSession();
    var participant = Participant.next();
    var enrolled = enroll(session, participant);
    var id = enrolled.path("participation_id").asString();
    var active = enrolled.path("connection_id").asString();
    var path = "/api/v1/participations/" + id;
    assertThat(send("POST", path + "/remove", professorA(), null).statusCode()).isEqualTo(409);
    assertThat(send("POST", path + "/approve", professorA(), null).statusCode()).isEqualTo(200);
    assertThat(send("POST", sessionPath(session, "/start"), professorA(), null).statusCode())
        .isEqualTo(200);
    var swap = enroll(session, participant);
    var awaiting = swap.path("connection_id").asString();
    assertThat(send("POST", path + "/remove", professorB(), null).statusCode()).isEqualTo(403);
    assertThat(send("POST", path + "/remove", participant.token(), null).statusCode())
        .isEqualTo(403);
    var response = send("POST", path + "/remove", professorA(), null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    assertThat(json(response).path("status").asString()).isEqualTo("ended");
    assertThat(connectionRow(active).get("status_conexao")).isEqualTo("encerrada");
    assertThat(connectionRow(awaiting).get("status_conexao")).isEqualTo("encerrada");
    assertThat(serverEvents(active, "participant_removed")).hasSize(1);
    assertThat(serverEvents(active, "participant_left")).isEmpty();
    assertThat(serverEvents(active, "participant_disconnected")).isEmpty();
    assertThat(send("POST", path + "/remove", professorA(), null).statusCode()).isEqualTo(409);
    assertThat(serverEvents(active, "participant_removed")).hasSize(1);
    var again = enroll(session, participant);
    assertThat(again.path("participation_id").asString()).isEqualTo(id);
    assertThat(again.path("status").asString()).isEqualTo("pending");
    assertThat(send("POST", path + "/approve", professorA(), null).statusCode()).isEqualTo(200);
  }

  // ---------------------------------------------------------------- sem conexão aberta

  @Test
  @DisplayName("Aprovar, recusar e sair sem conexão aberta: 409 e nada é gravado")
  void transicoesSemConexaoAberta() throws Exception {
    var session = createSession();
    var pending = enroll(session, Participant.next());
    var pendingId = pending.path("participation_id").asString();
    var participant = Participant.next();
    var approved = enroll(session, participant);
    var approvedId = approved.path("participation_id").asString();
    assertThat(
            send("POST", "/api/v1/participations/" + approvedId + "/approve", professorA(), null)
                .statusCode())
        .isEqualTo(200);
    // Como a T15 e a T54 farão ao encerrar conexões.
    closeConnection(pending.path("connection_id").asString());
    closeConnection(approved.path("connection_id").asString());

    for (var action : List.of("/approve", "/reject")) {
      var response =
          send("POST", "/api/v1/participations/" + pendingId + action, professorA(), null);
      assertThat(response.statusCode()).as(response.body()).isEqualTo(409);
    }
    var leave =
        send("POST", "/api/v1/participations/" + approvedId + "/leave", participant.token(), null);

    assertThat(leave.statusCode()).as(leave.body()).isEqualTo(409);
    assertThat(participationRow(pendingId).get("status_participacao")).isEqualTo("pendente");
    assertThat(participationRow(approvedId).get("status_participacao")).isEqualTo("confirmado");
    assertThat(published.of(ParticipanteAprovado.class, pendingId)).isEmpty();
    assertThat(published.of(ParticipanteRecusado.class, pendingId)).isEmpty();
    assertThat(published.of(ParticipanteSaiu.class, approvedId)).isEmpty();
  }

  // ---------------------------------------------------------------- TRN-03, DER-002, DER-004

  @Test
  @DisplayName(
      "TRN-03, DER-002 e DER-004 — computador separado da identidade e unicidades no banco")
  void trn03Der002Der004Unicidades() throws Exception {
    var hash = computerHash();
    var firstSession = createSession();
    var secondSession = createSession();
    var first = Participant.next();
    var second = Participant.next();

    var a = enroll(firstSession, first, hash, first.registration());
    var b = enroll(secondSession, second, hash, second.registration());

    // Dois participantes no mesmo computador: um computador, duas participações (RN-03).
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM computadores WHERE identificador_hash = ?",
                Integer.class,
                hash))
        .isEqualTo(1);
    assertThat(connectionRow(a.path("connection_id").asString()).get("computador_id"))
        .isEqualTo(connectionRow(b.path("connection_id").asString()).get("computador_id"));
    assertThat(a.path("participation_id")).isNotEqualTo(b.path("participation_id"));

    // DER-002: o mesmo identificador_hash duas vezes.
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO computadores (id, identificador_hash, nome_host, criado_em)"
                        + " VALUES (?, ?, 'LAB-DUPLICADO', now())",
                    UUID.randomUUID(),
                    hash))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uq_computadores_identificador_hash");

    // DER-004: a mesma (sessão, participante) duas vezes.
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO participacoes (id, sessao_id, participante_id,"
                        + " status_participacao, aviso_aceito_em, ingresso_tardio, criado_em)"
                        + " VALUES (?, ?::uuid, ?, 'pendente', now(), false, now())",
                    UUID.randomUUID(),
                    firstSession.id(),
                    userId(first.subject())))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uq_participacoes_sessao_participante");
  }

  // ---------------------------------------------------------------- P-01, CA-14

  @Test
  @DisplayName("P-01 — encerrar a sessão encerra participações abertas e conexões")
  void fimDaSessaoPeloProfessorEncerraParticipacoes() throws Exception {
    var session = createSession();
    var pending = enroll(session, Participant.next());
    var approved = enroll(session, Participant.next());
    var rejected = enroll(session, Participant.next());
    var approvedId = approved.path("participation_id").asString();
    var rejectedId = rejected.path("participation_id").asString();
    send("POST", "/api/v1/participations/" + approvedId + "/approve", professorA(), null);
    send("POST", "/api/v1/participations/" + rejectedId + "/reject", professorA(), null);

    var end = send("POST", sessionPath(session, "/end"), professorA(), null);

    assertThat(end.statusCode()).isEqualTo(200);
    var endedAt = Instant.parse(json(end).path("ended_at").asString());
    var pendingId = pending.path("participation_id").asString();
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(
            () ->
                assertThat(participationRow(pendingId).get("status_participacao"))
                    .isEqualTo("encerrado"));
    for (var enrolled : List.of(pending, approved)) {
      var row = participationRow(enrolled.path("participation_id").asString());
      assertThat(row.get("status_participacao")).isEqualTo("encerrado");
      assertThat(((Timestamp) row.get("encerrado_em")).toInstant()).isEqualTo(endedAt);
      var connection = connectionRow(enrolled.path("connection_id").asString());
      assertThat(connection.get("status_conexao")).isEqualTo("encerrada");
      assertThat(((Timestamp) connection.get("encerrado_em")).toInstant()).isEqualTo(endedAt);
    }
    assertThat(participationRow(rejectedId).get("status_participacao")).isEqualTo("rejeitado");
    assertThat(participationRow(rejectedId).get("encerrado_em")).isNull();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM eventos e JOIN conexoes c ON c.id = e.conexao_id"
                    + " JOIN participacoes p ON p.id = c.participacao_id"
                    + " WHERE p.sessao_id = ?::uuid AND e.tipo_evento = 'participant_left'",
                Integer.class,
                session.id()))
        .isZero();
    // Depois do fim, nada mais é conduzido (Q-09).
    assertThat(
            send("POST", "/api/v1/participations/" + pendingId + "/approve", professorA(), null)
                .statusCode())
        .isEqualTo(409);
  }

  @Test
  @DisplayName("P-01 — encerramento no horário-limite encerra as participações no horário-limite")
  void fimDaSessaoNoHorarioLimiteEncerraParticipacoes() throws Exception {
    var session = createSession();
    assertThat(send("POST", sessionPath(session, "/start"), professorA(), null).statusCode())
        .isEqualTo(200);
    var enrolled = enroll(session, Participant.next());
    var id = enrolled.path("participation_id").asString();
    send("POST", "/api/v1/participations/" + id + "/approve", professorA(), null);
    var deadline = Instant.now().minusSeconds(60).truncatedTo(ChronoUnit.SECONDS);
    jdbc.update(
        "UPDATE sessoes_avaliacao SET horario_limite = ? WHERE id = ?::uuid",
        Timestamp.from(deadline),
        session.id());

    assertThat(closeExpired.execute(Instant.now())).isGreaterThanOrEqualTo(1);

    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(
            () ->
                assertThat(participationRow(id).get("status_participacao")).isEqualTo("encerrado"));
    assertThat(((Timestamp) participationRow(id).get("encerrado_em")).toInstant())
        .isEqualTo(deadline);
    var connection = connectionRow(enrolled.path("connection_id").asString());
    assertThat(connection.get("status_conexao")).isEqualTo("encerrada");
    assertThat(((Timestamp) connection.get("encerrado_em")).toInstant()).isEqualTo(deadline);
  }

  // ---------------------------------------------------------------- apoio

  private Session createSession() throws Exception {
    var deadline = Instant.now().plus(Duration.ofHours(2)).truncatedTo(ChronoUnit.SECONDS);
    var response =
        send(
            "POST",
            "/api/v1/sessions",
            professorA(),
            """
            {"title":"Prova sintética","class_group":"INF3A","deadline":"%s","preset_id":"%s"}
            """
                .formatted(deadline, SYSTEM_PRESET_NO_AI));
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    var body = json(response);
    return new Session(body.path("id").asString(), body.path("code").asString());
  }

  private JsonNode enroll(Session session, Participant participant) throws Exception {
    return enroll(session, participant, computerHash(), participant.registration());
  }

  private JsonNode enroll(Session session, Participant participant, String hash, String windowsUser)
      throws Exception {
    var response =
        send(
            "POST",
            "/api/v1/enrollments",
            participant.token(),
            enrollBody(
                session.code(),
                Instant.now().truncatedTo(ChronoUnit.SECONDS),
                hash,
                "LAB01-PC07",
                windowsUser,
                EMPTY_INITIAL_STATE));
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    return json(response);
  }

  private static String enrollBody(String code) {
    return enrollBody(
        code,
        Instant.now().truncatedTo(ChronoUnit.SECONDS),
        computerHash(),
        "LAB01-PC07",
        "aluno.exemplo",
        EMPTY_INITIAL_STATE);
  }

  private static String enrollBody(
      String code,
      Instant notice,
      String hash,
      String hostname,
      String windowsUser,
      String initialState) {
    return """
        {"code":"%s","notice_accepted_at":"%s","computer_id_hash":"%s","hostname":"%s",
         "windows_user":"%s","os":"Windows 11 Pro 23H2","initial_state":%s}
        """
        .formatted(code, notice, hash, hostname, windowsUser.replace("\\", "\\\\"), initialState);
  }

  /** Hash sintético de computador, diferente a cada chamada. */
  private static String computerHash() {
    return (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
  }

  private JsonNode participations(Session session, String token) throws Exception {
    var response = send("GET", sessionPath(session, "/participations"), token, null);
    assertThat(response.statusCode()).isEqualTo(200);
    return json(response);
  }

  private static String sessionPath(Session session, String suffix) {
    return "/api/v1/sessions/" + session.id() + suffix;
  }

  private Map<String, Object> participationRow(String id) {
    return jdbc.queryForMap(
        "SELECT sessao_id, participante_id, status_participacao::text AS status_participacao,"
            + " aviso_aceito_em, ingresso_tardio, verificado_por_id, verificado_em, encerrado_em"
            + " FROM participacoes WHERE id = ?::uuid",
        id);
  }

  private Map<String, Object> connectionRow(String id) {
    return jdbc.queryForMap(
        "SELECT participacao_id, computador_id, status_conexao::text AS status_conexao,"
            + " conta_so_divergente, encerrado_em FROM conexoes WHERE id = ?::uuid",
        id);
  }

  private void closeConnection(String id) {
    jdbc.update(
        "UPDATE conexoes SET status_conexao = 'encerrada', encerrado_em = now()"
            + " WHERE id = ?::uuid",
        id);
  }

  private List<Map<String, Object>> serverEvents(String connectionId, String type) {
    return jdbc.queryForList(
        "SELECT origem::text AS origem, classificacao::text AS classificacao, numero_sequencia,"
            + " assinatura, dados_evento::text AS dados_evento FROM eventos"
            + " WHERE conexao_id = ?::uuid AND tipo_evento = ?",
        connectionId,
        type);
  }

  private int participationCount(String sessionId) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM participacoes WHERE sessao_id = ?::uuid", Integer.class, sessionId);
  }

  private UUID userId(String subject) {
    return jdbc.queryForObject(
        "SELECT id FROM usuarios WHERE identity_subject = ?", UUID.class, subject);
  }

  private UUID computerId(String hash) {
    return jdbc.queryForObject(
        "SELECT id FROM computadores WHERE identificador_hash = ?", UUID.class, hash);
  }

  private static String professorA() {
    return token(
        TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, "Professor A", "professor");
  }

  private static String professorB() {
    return token(
        TestUsers.PROFESSOR_B, TestUsers.PROFESSOR_B_REGISTRATION, "Professor B", "professor");
  }

  private static String coordinator() {
    return token(
        TestUsers.COORDINATOR, TestUsers.COORDINATOR_REGISTRATION, "Coordenador", "coordenador");
  }

  static String token(String subject, String registration, String name, String role) {
    return FakeIssuer.shared()
        .accessToken(
            claims ->
                claims
                    .subject(subject)
                    .claim("matricula", registration)
                    .claim("name", name)
                    .claim(
                        "realm_access", Map.of("roles", List.of(role, FakeIssuer.DEFAULT_ROLES))));
  }

  private HttpResponse<String> send(String method, String path, String token, String body)
      throws Exception {
    var builder =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(10))
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body));
    if (token != null) {
      builder.header("Authorization", "Bearer " + token);
    }
    if (body != null) {
      builder.header("Content-Type", "application/json");
    }
    return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  private static JsonNode json(HttpResponse<String> response) {
    return ApiHttpTest.json(response.body());
  }

  private static JsonNode byId(JsonNode array, String id) {
    for (var node : array) {
      if (node.path("id").asString().equals(id)) {
        return node;
      }
    }
    throw new AssertionError("id ausente: " + id);
  }
}
