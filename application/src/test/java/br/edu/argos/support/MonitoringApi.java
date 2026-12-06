package br.edu.argos.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import tools.jackson.databind.JsonNode;

/**
 * Rotas reais usadas pelos testes do lote de eventos (SPEC-015): sessão, ingresso, aprovação,
 * heartbeat e o próprio lote. Usuários, matrículas e computadores são sintéticos.
 */
public final class MonitoringApi {

  public static final String PRESET_NO_AI = "ca7a1060-0000-4000-8000-000000000901";
  public static final String PRESET_NO_AI_NO_CHAT = "ca7a1060-0000-4000-8000-000000000902";

  private static final String EMPTY_INITIAL_STATE =
      """
      {"programs":[],"browser_extensions":[],"vscode_extensions":[],"monitors":[],
       "network":{"interfaces":[]},"proxy":{"enabled":false}}
      """;
  private static final HttpClient CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private static final AtomicInteger REGISTRATIONS = new AtomicInteger(93_000_000);

  private final int port;

  public MonitoringApi(int port) {
    this.port = port;
  }

  public record Session(String id, String code) {}

  /** Participante sintético com {@code sub}, matrícula e nome próprios. */
  public record Participant(String subject, String registration, String name) {

    public static Participant next() {
      var registration = String.valueOf(REGISTRATIONS.incrementAndGet());
      return new Participant(
          UUID.randomUUID().toString(), registration, "Participante " + registration);
    }

    public String token() {
      return MonitoringApi.token(subject, registration, name, "participante");
    }
  }

  public record Enrolled(String participationId, String connectionId, Participant participant) {

    public String eventsPath() {
      return "/api/v1/connections/" + connectionId + "/events";
    }
  }

  public Session createSession(String presetId) throws Exception {
    var deadline = Instant.now().plus(Duration.ofHours(2)).truncatedTo(ChronoUnit.SECONDS);
    var response =
        send(
            "POST",
            "/api/v1/sessions",
            professorA(),
            """
            {"title":"Prova sintética","class_group":"INF3A","deadline":"%s","preset_id":"%s"}
            """
                .formatted(deadline, presetId));
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    var body = json(response);
    return new Session(body.path("id").asString(), body.path("code").asString());
  }

  /** Troca o preset antes do início: a sessão passa a ter a versão 2 da blacklist. */
  public void changePreset(Session session, String presetId) throws Exception {
    var response =
        send(
            "PATCH",
            "/api/v1/sessions/" + session.id(),
            professorA(),
            "{\"preset_id\":\"" + presetId + "\"}");
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
  }

  public void start(Session session) throws Exception {
    var response = send("POST", "/api/v1/sessions/" + session.id() + "/start", professorA(), null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
  }

  public void end(Session session) throws Exception {
    var response = send("POST", "/api/v1/sessions/" + session.id() + "/end", professorA(), null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
  }

  public Enrolled enroll(Session session) throws Exception {
    return enrollOn(session, Participant.next(), computerHash());
  }

  /**
   * Pedido com outro usuário do Windows, que gera o alerta do servidor {@code
   * windows_user_mismatch} (RN-05A); {@code null} usa a matrícula.
   */
  public Enrolled enroll(Session session, String windowsUser) throws Exception {
    var participant = Participant.next();
    return enrolled(enroll(session, participant, computerHash(), windowsUser), participant);
  }

  /** Novo pedido do mesmo participante, como depois da recusa (SPEC-013, PT-PD-09). */
  public Enrolled enroll(Session session, Participant participant) throws Exception {
    return enrollOn(session, participant, computerHash());
  }

  /**
   * Pedido de ingresso do participante no computador do hash (SPEC-028): o mesmo participante pode
   * pedir em outro computador. Sem {@code windowsUser}, usa a matrícula.
   */
  public HttpResponse<String> enroll(
      Session session, Participant participant, String computerHash, String windowsUser)
      throws Exception {
    return send(
        "POST",
        "/api/v1/enrollments",
        participant.token(),
        """
        {"code":"%s","notice_accepted_at":"%s","computer_id_hash":"%s","hostname":"LAB01-PC07",
         "windows_user":"%s","os":"Windows 11 Pro 23H2","initial_state":%s}
        """
            .formatted(
                session.code(),
                Instant.now().truncatedTo(ChronoUnit.SECONDS),
                computerHash,
                windowsUser == null ? participant.registration() : windowsUser,
                EMPTY_INITIAL_STATE));
  }

  /** Pedido no computador do hash, que precisa responder 201. */
  public Enrolled enrollOn(Session session, Participant participant, String computerHash)
      throws Exception {
    return enrolled(enroll(session, participant, computerHash, null), participant);
  }

  /** Hash sintético de computador, com 64 caracteres hexadecimais. */
  public static String computerHash() {
    return (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
  }

  /** Autorização da troca de computador pelo professor do token (SPEC-028, seção 7.5). */
  public HttpResponse<String> authorize(String token, String participationId, String connectionId)
      throws Exception {
    return send(
        "POST",
        "/api/v1/participations/" + participationId + "/connections/" + connectionId + "/authorize",
        token,
        null);
  }

  public void approve(Enrolled enrolled) throws Exception {
    decide(enrolled, "/approve");
  }

  private static Enrolled enrolled(HttpResponse<String> response, Participant participant) {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    var body = json(response);
    return new Enrolled(
        body.path("participation_id").asString(),
        body.path("connection_id").asString(),
        participant);
  }

  public Enrolled enrollAndApprove(Session session) throws Exception {
    var enrolled = enroll(session);
    decide(enrolled, "/approve");
    return enrolled;
  }

  public void reject(Enrolled enrolled) throws Exception {
    decide(enrolled, "/reject");
  }

  public HttpResponse<String> heartbeat(Enrolled enrolled, long lastSequence, boolean credentials)
      throws Exception {
    return send(
        "POST",
        "/api/v1/connections/" + enrolled.connectionId() + "/heartbeat",
        enrolled.participant().token(),
        "{\"last_sequence\":%d,\"blacklist_version\":1,\"has_credentials\":%b}"
            .formatted(lastSequence, credentials));
  }

  /**
   * Cliente simulado com a chave HMAC da primeira entrega, que vale a partir da sequência {@code
   * lastSequence + 1} (SPEC-014, Q-12). A sessão precisa estar em andamento.
   */
  public SimulatedClient client(Enrolled enrolled) throws Exception {
    var client = new SimulatedClient(enrolled.connectionId());
    renewKey(client, enrolled, 0);
    return client;
  }

  /** Nova entrega da chave, como depois de reinício: o cliente informa a última sequência. */
  public void renewKey(SimulatedClient client, Enrolled enrolled, long lastSequence)
      throws Exception {
    var response = heartbeat(enrolled, lastSequence, false);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    var key = json(response).path("hmac_key").asString();
    assertThat(key).isNotEmpty();
    client.useKey(key, lastSequence + 1);
  }

  public HttpResponse<String> events(Enrolled enrolled, String body) throws Exception {
    return send("POST", enrolled.eventsPath(), enrolled.participant().token(), body);
  }

  public static String professorA() {
    return token(
        TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, "Professor A", "professor");
  }

  public static String token(String subject, String registration, String name, String role) {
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

  public HttpResponse<String> send(String method, String path, String token, String body)
      throws Exception {
    var builder =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(15))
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

  public static JsonNode json(HttpResponse<String> response) {
    return ApiHttpTest.json(response.body());
  }

  private void decide(Enrolled enrolled, String action) throws Exception {
    var response =
        send(
            "POST",
            "/api/v1/participations/" + enrolled.participationId() + action,
            professorA(),
            null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
  }
}
