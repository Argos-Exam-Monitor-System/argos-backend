package br.edu.argos.participation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.edu.argos.participation.api.ChaveHmacEntregue;
import br.edu.argos.participation.api.ParticipanteDesconectado;
import br.edu.argos.participation.api.ParticipanteReconectado;
import br.edu.argos.participation.domain.HmacKeyDerivation;
import br.edu.argos.participation.usecases.DetectDisconnectionsUseCase;
import br.edu.argos.sessions.api.CanonicalJson;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestUsers;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.LinkedHashMap;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Heartbeat, blacklist assinada, token da prova, chave HMAC e desconexão (SPEC-014) com PostgreSQL
 * real. Os dados são sintéticos; a chave de assinatura e o segredo HMAC são efêmeros, gerados na
 * subida. A detecção de presença agendada fica desligada neste teste: os casos de desconexão chamam
 * o caso de uso com o instante escolhido, depois de recuar os horários no banco.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
@Import(HeartbeatApiIntegrationTest.PublishedEvents.class)
class HeartbeatApiIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  static final String PRESET_NO_AI = "ca7a1060-0000-4000-8000-000000000901";
  static final String PRESET_NO_AI_NO_CHAT = "ca7a1060-0000-4000-8000-000000000902";

  static final String EMPTY_INITIAL_STATE =
      """
      {"programs":[],"browser_extensions":[],"vscode_extensions":[],"monitors":[],
       "network":{"interfaces":[]},"proxy":{"enabled":false}}
      """;

  private static final HttpClient CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final AtomicInteger REGISTRATIONS = new AtomicInteger(92_000_000);

  @LocalServerPort private int port;

  @Autowired private JdbcTemplate jdbc;
  @Autowired private PublishedEvents published;
  @Autowired private DetectDisconnectionsUseCase detectDisconnections;
  @Autowired private HmacKeyDerivation hmacKeys;

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    registry.add(ApiHttpTest.EVENT_CONSUMER_STARTUP_PROPERTY, () -> "false");
    registry.add("argos.sessions.deadline-check-interval", () -> "PT1H");
    registry.add("argos.participation.presence-initial-delay", () -> "PT1H");
  }

  /** Ouvinte de teste: guarda os eventos internos da presença e da chave HMAC. */
  @TestConfiguration(proxyBeanMethods = false)
  static class PublishedEvents {

    final List<Object> events = new CopyOnWriteArrayList<>();

    @Bean
    PublishedEventsListener heartbeatEventsListener() {
      return new PublishedEventsListener(events);
    }

    <T> List<T> of(Class<T> type, String connectionId) {
      return events.stream()
          .filter(type::isInstance)
          .map(type::cast)
          .filter(event -> connectionOf(event).equals(connectionId))
          .toList();
    }

    private static String connectionOf(Object event) {
      return switch (event) {
        case ParticipanteDesconectado disconnected -> disconnected.connectionId().toString();
        case ParticipanteReconectado reconnected -> reconnected.connectionId().toString();
        case ChaveHmacEntregue delivered -> delivered.connectionId().toString();
        default -> "";
      };
    }
  }

  record PublishedEventsListener(List<Object> events) {

    @EventListener
    void on(ParticipanteDesconectado event) {
      events.add(event);
    }

    @EventListener
    void on(ParticipanteReconectado event) {
      events.add(event);
    }

    @EventListener
    void on(ChaveHmacEntregue event) {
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
      return HeartbeatApiIntegrationTest.token(subject, registration, name, "participante");
    }
  }

  record Session(String id, String code) {}

  record Enrolled(String participationId, String connectionId, Participant participant) {}

  // ---------------------------------------------------------------- CT-033, TRN-06

  @Test
  @DisplayName("CT-033 e TRN-06 — antes do início não há credenciais, blacklist nem desconexão")
  void ct033Trn06MonitoramentoAntesDoInicio() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var enrolled = enrollAndApprove(session);

    var response = heartbeat(enrolled, 0, 0, false);

    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    var body = json(response);
    assertThat(body.path("session_status").asString()).isEqualTo("created");
    assertThat(body.path("participation_status").asString()).isEqualTo("approved");
    assertThat(body.path("blacklist_version").asInt()).isEqualTo(1);
    assertThat(body.path("deadline").isMissingNode()).isFalse();
    assertThat(body.path("server_time").isMissingNode()).isFalse();
    assertThat(body.has("blacklist")).isFalse();
    assertThat(body.has("proof_token")).isFalse();
    assertThat(body.has("hmac_key")).isFalse();
    assertThat(serverEvents(enrolled.connectionId(), "hmac_key_reissued")).isEmpty();

    // Sem heartbeat há muito tempo, mas a sessão não começou: nada é monitorado.
    ageConnection(enrolled, Duration.ofMinutes(5));
    detectDisconnections.execute(now());
    assertThat(connectionRow(enrolled.connectionId()).get("status_conexao")).isEqualTo("online");
    assertThat(serverEvents(enrolled.connectionId(), "participant_disconnected")).isEmpty();
  }

  // ---------------------------------------------------------------- CT-034, NFR-29

  @Test
  @DisplayName("CT-034 e NFR-29 — blacklist assinada em ES256 sobre o JSON canônico, pelo JWKS")
  void ct034Nfr29BlacklistAssinada() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var enrolled = enrollAndApprove(session);
    start(session);
    assertThat(versionRow(session.id(), 1).get("assinatura")).isEqualTo("");

    var body = json(heartbeat(enrolled, 0, 0, true));

    var blacklist = body.path("blacklist");
    assertThat(blacklist.path("version").asInt()).isEqualTo(1);
    assertThat(blacklist.path("items").isArray()).isTrue();
    assertThat(blacklist.path("items").size()).isGreaterThan(14);
    var jwks = jwks();
    assertThat(blacklist.path("kid").asString()).isEqualTo(jwks.getKeys().getFirst().getKeyID());

    // O cliente canonicaliza o que recebeu e confere com a chave pública do JWKS.
    var signed = signedBytes(blacklist.path("version"), blacklist.path("items"));
    var signature = blacklist.path("signature").asString();
    assertThat(verify(jwks, signed, signature)).isTrue();
    assertThat(Base64.getUrlDecoder().decode(signature)).hasSize(64);
    assertThat(signature).doesNotContain("=");

    // Os itens entregues são o conteúdo gravado na versão; a assinatura fica gravada.
    var stored = JSON.readTree(versionRow(session.id(), 1).get("conteudo").toString());
    assertThat(CanonicalJson.serialize(tree(blacklist.path("items"))))
        .isEqualTo(CanonicalJson.serialize(tree(stored.path("items"))));
    assertThat(versionRow(session.id(), 1).get("assinatura")).isEqualTo(signature);

    // Lista adulterada ou assinatura trocada: a verificação falha (o cliente rejeita, T24).
    var tampered = (List<Object>) tree(blacklist.path("items"));
    @SuppressWarnings("unchecked")
    var first = (Map<String, Object>) tampered.getFirst();
    first.put("name", "Item adulterado");
    var tamperedBytes = canonicalBytes(1, tampered);
    assertThat(verify(jwks, tamperedBytes, signature)).isFalse();
    assertThat(verify(jwks, canonicalBytes(2, tree(blacklist.path("items"))), signature)).isFalse();
    var otherSignature = json(heartbeat(enrolled, 0, 0, true)).path("blacklist");
    assertThat(otherSignature.path("signature").asString()).isEqualTo(signature);
    var flipped = Base64.getUrlDecoder().decode(signature);
    flipped[10] ^= 0x01;
    assertThat(
            verify(jwks, signed, Base64.getUrlEncoder().withoutPadding().encodeToString(flipped)))
        .isFalse();

    // Com a versão vigente, a lista não vem de novo (RF-25).
    var current = json(heartbeat(enrolled, 0, 1, true));
    assertThat(current.path("blacklist_version").asInt()).isEqualTo(1);
    assertThat(current.has("blacklist")).isFalse();
  }

  // ---------------------------------------------------------------- CT-035

  @Test
  @DisplayName("CT-035 — a versão muda no heartbeat e o cliente baixa a lista nova")
  void ct035AtualizarBlacklistPorVersao() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var enrolled = enrollAndApprove(session);
    assertThat(json(heartbeat(enrolled, 0, 0, true)).path("blacklist_version").asInt())
        .isEqualTo(1);

    // O professor troca o preset antes do início: versão 2 (SPEC-011, seção 7.6).
    var patch =
        send(
            "PATCH",
            "/api/v1/sessions/" + session.id(),
            professorA(),
            "{\"preset_id\":\"%s\"}".formatted(PRESET_NO_AI_NO_CHAT));
    assertThat(patch.statusCode()).as(patch.body()).isEqualTo(200);
    var beforeStart = json(heartbeat(enrolled, 0, 1, true));
    assertThat(beforeStart.path("blacklist_version").asInt()).isEqualTo(2);
    assertThat(beforeStart.has("blacklist")).isFalse();

    start(session);
    var stale = json(heartbeat(enrolled, 0, 1, true));
    assertThat(stale.path("blacklist_version").asInt()).isEqualTo(2);
    var blacklist = stale.path("blacklist");
    assertThat(blacklist.path("version").asInt()).isEqualTo(2);
    assertThat(names(blacklist.path("items"))).contains("WhatsApp Desktop");
    assertThat(
            verify(
                jwks(),
                signedBytes(blacklist.path("version"), blacklist.path("items")),
                blacklist.path("signature").asString()))
        .isTrue();
    assertThat(versionRow(session.id(), 1).get("assinatura")).isEqualTo("");

    var updated = json(heartbeat(enrolled, 0, 2, true));
    assertThat(updated.has("blacklist")).isFalse();
  }

  // ---------------------------------------------------------------- CT-017

  @Test
  @DisplayName("CT-017 — o novo horário-limite chega no heartbeat seguinte, com o token ajustado")
  void ct017AlterarHorarioLimiteDuranteASessao() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var enrolled = enrollAndApprove(session);
    start(session);

    var before = json(heartbeat(enrolled, 0, 1, true));
    var deadline = Instant.parse(before.path("deadline").asString());
    assertThat(claims(before.path("proof_token").asString()).getExpirationTime().toInstant())
        .isEqualTo(deadline.plus(Duration.ofMinutes(10)));

    var newDeadline = deadline.plus(Duration.ofMinutes(30));
    var patch =
        send(
            "PATCH",
            "/api/v1/sessions/" + session.id() + "/deadline",
            professorA(),
            "{\"deadline\":\"%s\"}".formatted(newDeadline));
    assertThat(patch.statusCode()).as(patch.body()).isEqualTo(200);

    var after = json(heartbeat(enrolled, 0, 1, true));
    assertThat(Instant.parse(after.path("deadline").asString())).isEqualTo(newDeadline);
    assertThat(claims(after.path("proof_token").asString()).getExpirationTime().toInstant())
        .isEqualTo(newDeadline.plus(Duration.ofMinutes(10)));
  }

  // ---------------------------------------------------------------- token e chave HMAC

  @Test
  @DisplayName("Token da prova ES256 pelo JWKS e chave HMAC nova a cada entrega")
  void tokenDaProvaEChaveHmac() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var enrolled = enrollAndApprove(session);
    start(session);

    var first = json(heartbeat(enrolled, 0, 1, false));

    // Token da prova (BCK-B6, API-Q-07; SPEC-006, seção 7.8).
    var jwt = SignedJWT.parse(first.path("proof_token").asString());
    var jwk = jwks().getKeys().getFirst().toECKey();
    assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.ES256);
    assertThat(jwt.getHeader().getKeyID()).isEqualTo(jwk.getKeyID());
    assertThat(jwt.getHeader().getType().getType()).isEqualTo("JWT");
    assertThat(jwt.verify(new ECDSAVerifier(jwk))).isTrue();
    var claims = jwt.getJWTClaimsSet();
    assertThat(claims.getIssuer()).isEqualTo("argos-api");
    assertThat(claims.getAudience()).containsExactly("argos-evidence");
    assertThat(claims.getJWTID()).isNotBlank();
    assertThat(claims.getIssueTime()).isNotNull();
    assertThat(claims.getStringClaim("session_id")).isEqualTo(session.id());
    assertThat(claims.getStringClaim("participation_id")).isEqualTo(enrolled.participationId());
    assertThat(claims.getStringClaim("connection_id")).isEqualTo(enrolled.connectionId());
    var payload = JSON.readTree(jwt.getPayload().toString());
    assertThat(payload.path("aud").isString()).isTrue();

    // Chave HMAC: 32 bytes, derivada do id do hmac_key_reissued (P-01), nunca gravada.
    var key = Base64.getDecoder().decode(first.path("hmac_key").asString());
    assertThat(key).hasSize(32);
    var events = serverEvents(enrolled.connectionId(), "hmac_key_reissued");
    assertThat(events).hasSize(1);
    var event = events.getFirst();
    assertThat(event.get("origem")).isEqualTo("servidor");
    assertThat(event.get("classificacao")).isEqualTo("registro");
    assertThat(event.get("numero_sequencia")).isNull();
    assertThat(event.get("assinatura")).isNull();
    assertThat(JSON.readTree(event.get("dados_evento").toString()).path("from_sequence").asLong())
        .isEqualTo(1);
    assertThat(hmacKeys.keyFor(UUID.fromString(enrolled.connectionId()), (UUID) event.get("id")))
        .isEqualTo(key);
    assertThat(event.get("dados_evento").toString())
        .doesNotContain(first.path("hmac_key").asString());
    assertThat(published.of(ChaveHmacEntregue.class, enrolled.connectionId())).hasSize(1);

    // Com a chave em memória, só o token vem; uma nova entrega é uma chave nova.
    var withCredentials = json(heartbeat(enrolled, 5, 1, true));
    assertThat(withCredentials.has("hmac_key")).isFalse();
    assertThat(withCredentials.path("proof_token").asString()).isNotBlank();
    var again = json(heartbeat(enrolled, 7, 1, false));
    assertThat(again.path("hmac_key").asString()).isNotEqualTo(first.path("hmac_key").asString());
    var reissued = serverEvents(enrolled.connectionId(), "hmac_key_reissued");
    assertThat(reissued).hasSize(2);
    assertThat(reissued)
        .extracting(row -> JSON.readTree(row.get("dados_evento").toString()))
        .extracting(data -> data.path("from_sequence").asLong())
        .containsExactlyInAnyOrder(1L, 8L);
  }

  // ---------------------------------------------------------------- CT-105, NFR-31, TRN-10

  @Test
  @DisplayName("CT-105, NFR-31 e TRN-10 — mais de 15 s sem heartbeat: desconectado, com alerta")
  void ct105Nfr31Trn10ClienteSemSinalDePresenca() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var enrolled = enrollAndApprove(session);
    var pending = enroll(session, Participant.next());
    start(session);
    assertThat(heartbeat(enrolled, 0, 1, true).statusCode()).isEqualTo(200);

    var now = now();
    var lastSeen = now.minus(Duration.ofSeconds(15));
    setTimes(enrolled, lastSeen, now.minus(Duration.ofMinutes(1)));
    jdbc.update(
        "UPDATE conexoes SET visto_por_ultimo_em = ? WHERE id = ?::uuid",
        Timestamp.from(now.minus(Duration.ofMinutes(1))),
        pending.connectionId());

    // Exatamente 15 s ainda não é desconexão; o pendente nunca é monitorado.
    detectDisconnections.execute(now);
    assertThat(connectionRow(enrolled.connectionId()).get("status_conexao")).isEqualTo("online");

    var later = now.plusMillis(1);
    detectDisconnections.execute(later);

    assertThat(connectionRow(enrolled.connectionId()).get("status_conexao")).isEqualTo("offline");
    assertThat(connectionRow(pending.connectionId()).get("status_conexao")).isEqualTo("online");
    assertThat(serverEvents(pending.connectionId(), "participant_disconnected")).isEmpty();
    var alerts = serverEvents(enrolled.connectionId(), "participant_disconnected");
    assertThat(alerts).hasSize(1);
    var alert = alerts.getFirst();
    assertThat(alert.get("origem")).isEqualTo("servidor");
    assertThat(alert.get("classificacao")).isEqualTo("alerta");
    assertThat(alert.get("numero_sequencia")).isNull();
    assertThat(alert.get("assinatura")).isNull();
    assertThat(alert.get("item_blacklist")).isNull();
    assertThat(((Timestamp) alert.get("ocorrido_em")).toInstant())
        .isEqualTo(lastSeen.plus(Duration.ofSeconds(15)));
    assertThat(
            Instant.parse(
                JSON.readTree(alert.get("dados_evento").toString())
                    .path("last_seen_at")
                    .asString()))
        .isEqualTo(lastSeen);
    var disconnected = published.of(ParticipanteDesconectado.class, enrolled.connectionId());
    assertThat(disconnected).hasSize(1);
    assertThat(disconnected.getFirst().participationId().toString())
        .isEqualTo(enrolled.participationId());

    // TRN-10: nenhuma consequência automática; a participação continua aprovada.
    assertThat(participationStatus(enrolled.participationId())).isEqualTo("confirmado");
    detectDisconnections.execute(later.plusSeconds(30));
    assertThat(serverEvents(enrolled.connectionId(), "participant_disconnected")).hasSize(1);

    // O heartbeat volta: online e o registro da volta, que fecha o intervalo.
    var back = heartbeat(enrolled, 0, 1, true);
    assertThat(back.statusCode()).isEqualTo(200);
    assertThat(json(back).path("participation_status").asString()).isEqualTo("approved");
    assertThat(connectionRow(enrolled.connectionId()).get("status_conexao")).isEqualTo("online");
    var reconnected = serverEvents(enrolled.connectionId(), "participant_reconnected");
    assertThat(reconnected).hasSize(1);
    assertThat(reconnected.getFirst().get("classificacao")).isEqualTo("registro");
    assertThat(reconnected.getFirst().get("dados_evento").toString()).isEqualTo("{}");
    assertThat(published.of(ParticipanteReconectado.class, enrolled.connectionId())).hasSize(1);
  }

  @Test
  @DisplayName("Q-14 — a contagem dos 15 s parte do início e da aprovação")
  void contagemPartirDoInicioEDaAprovacao() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var enrolled = enrollAndApprove(session);
    start(session);

    var now = now();
    var old = Timestamp.from(now.minus(Duration.ofMinutes(5)));

    // Heartbeat e aprovação antigos, mas a sessão começou agora: ainda dentro do limite.
    jdbc.update(
        "UPDATE conexoes SET visto_por_ultimo_em = ? WHERE id = ?::uuid",
        old,
        enrolled.connectionId());
    jdbc.update(
        "UPDATE participacoes SET verificado_em = ? WHERE id = ?::uuid",
        old,
        enrolled.participationId());
    jdbc.update(
        "UPDATE sessoes_avaliacao SET iniciado_em = ? WHERE id = ?::uuid",
        Timestamp.from(now.minus(Duration.ofSeconds(5))),
        session.id());
    detectDisconnections.execute(now);
    assertThat(connectionRow(enrolled.connectionId()).get("status_conexao")).isEqualTo("online");

    // Início antigo, mas a aprovação é recente (ingresso tardio): também dentro do limite.
    jdbc.update(
        "UPDATE sessoes_avaliacao SET iniciado_em = ? WHERE id = ?::uuid", old, session.id());
    jdbc.update(
        "UPDATE participacoes SET verificado_em = ? WHERE id = ?::uuid",
        Timestamp.from(now.minus(Duration.ofSeconds(5))),
        enrolled.participationId());
    detectDisconnections.execute(now);
    assertThat(connectionRow(enrolled.connectionId()).get("status_conexao")).isEqualTo("online");
    assertThat(serverEvents(enrolled.connectionId(), "participant_disconnected")).isEmpty();

    // Os três antigos: desconectado.
    jdbc.update(
        "UPDATE participacoes SET verificado_em = ? WHERE id = ?::uuid",
        old,
        enrolled.participationId());
    detectDisconnections.execute(now);
    assertThat(connectionRow(enrolled.connectionId()).get("status_conexao")).isEqualTo("offline");
    assertThat(serverEvents(enrolled.connectionId(), "participant_disconnected")).hasSize(1);
  }

  // ---------------------------------------------------------------- TRN-07

  @Test
  @DisplayName("TRN-07 — depois do fim, o heartbeat informa e não entrega credenciais")
  void trn07FinalizacaoEncerraAutorizacao() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var enrolled = enrollAndApprove(session);
    start(session);
    assertThat(json(heartbeat(enrolled, 0, 0, false)).has("hmac_key")).isTrue();

    var end = send("POST", "/api/v1/sessions/" + session.id() + "/end", professorA(), null);
    assertThat(end.statusCode()).as(end.body()).isEqualTo(200);
    await()
        .atMost(Duration.ofSeconds(10))
        .until(() -> connectionRow(enrolled.connectionId()).get("encerrado_em") != null);

    var response = heartbeat(enrolled, 3, 0, false);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    var body = json(response);
    assertThat(body.path("session_status").asString()).isEqualTo("finished");
    assertThat(body.path("participation_status").asString()).isEqualTo("ended");
    assertThat(body.has("blacklist")).isFalse();
    assertThat(body.has("proof_token")).isFalse();
    assertThat(body.has("hmac_key")).isFalse();
    assertThat(serverEvents(enrolled.connectionId(), "hmac_key_reissued")).hasSize(1);

    ageConnection(enrolled, Duration.ofMinutes(5));
    detectDisconnections.execute(now());
    assertThat(serverEvents(enrolled.connectionId(), "participant_disconnected")).isEmpty();
  }

  // ---------------------------------------------------------------- Q-05 e acesso

  @Test
  @DisplayName("Q-05 — recusa informada pelo heartbeat; conexão substituída responde 409")
  void recusaEConexaoSubstituida() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var rejected = enroll(session, Participant.next());
    var reject =
        send(
            "POST",
            "/api/v1/participations/" + rejected.participationId() + "/reject",
            professorA(),
            null);
    assertThat(reject.statusCode()).isEqualTo(200);

    var response = heartbeat(rejected, 0, 0, false);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    assertThat(json(response).path("participation_status").asString()).isEqualTo("rejected");
    assertThat(json(response).has("hmac_key")).isFalse();

    // Pendente que pede de novo em outro computador: a conexão antiga foi substituída.
    var participant = Participant.next();
    var firstComputer = enroll(session, participant);
    var secondComputer = enroll(session, participant);
    assertThat(secondComputer.connectionId()).isNotEqualTo(firstComputer.connectionId());
    assertThat(heartbeat(firstComputer, 0, 0, false).statusCode()).isEqualTo(409);
    var current = heartbeat(secondComputer, 0, 0, false);
    assertThat(current.statusCode()).isEqualTo(200);
    assertThat(json(current).path("participation_status").asString()).isEqualTo("pending");
  }

  @Test
  @DisplayName("Acesso ao heartbeat e ao JWKS")
  void acessoAoHeartbeatEAoJwks() throws Exception {
    var session = createSession(PRESET_NO_AI);
    var enrolled = enroll(session, Participant.next());
    var path = "/api/v1/connections/" + enrolled.connectionId() + "/heartbeat";
    var body = heartbeatBody(0, 0, false);

    assertThat(send("POST", path, null, body).statusCode()).isEqualTo(401);
    assertThat(send("POST", path, professorA(), body).statusCode()).isEqualTo(403);
    var other = Participant.next();
    enroll(session, other);
    assertThat(send("POST", path, other.token(), body).statusCode()).isEqualTo(403);
    assertThat(
            send(
                    "POST",
                    "/api/v1/connections/" + UUID.randomUUID() + "/heartbeat",
                    enrolled.participant().token(),
                    body)
                .statusCode())
        .isEqualTo(404);
    var invalid =
        send(
            "POST",
            path,
            enrolled.participant().token(),
            "{\"last_sequence\":-1,\"blacklist_version\":0}");
    assertThat(invalid.statusCode()).isEqualTo(400);
    assertThat(connectionRow(enrolled.connectionId()).get("status_conexao")).isEqualTo("online");

    // JWKS público, sem ler o header Authorization.
    for (var token : new String[] {null, "token-invalido", professorA()}) {
      var jwks = send("GET", "/.well-known/jwks.json", token, null);
      assertThat(jwks.statusCode()).isEqualTo(200);
      var key = json(jwks).path("keys").get(0);
      assertThat(key.path("kty").asString()).isEqualTo("EC");
      assertThat(key.path("crv").asString()).isEqualTo("P-256");
      assertThat(key.path("alg").asString()).isEqualTo("ES256");
      assertThat(key.path("use").asString()).isEqualTo("sig");
      assertThat(key.has("d")).isFalse();
    }
    assertThat(send("POST", "/.well-known/jwks.json", null, "{}").statusCode()).isEqualTo(403);
    assertThat(send("GET", "/.well-known/openid-configuration", null, null).statusCode())
        .isEqualTo(403);
  }

  // ---------------------------------------------------------------- apoio

  private Session createSession(String presetId) throws Exception {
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

  private void start(Session session) throws Exception {
    var response = send("POST", "/api/v1/sessions/" + session.id() + "/start", professorA(), null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
  }

  private Enrolled enroll(Session session, Participant participant) throws Exception {
    var response =
        send(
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
                    (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", ""),
                    participant.registration(),
                    EMPTY_INITIAL_STATE));
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    var body = json(response);
    return new Enrolled(
        body.path("participation_id").asString(),
        body.path("connection_id").asString(),
        participant);
  }

  private Enrolled enrollAndApprove(Session session) throws Exception {
    var enrolled = enroll(session, Participant.next());
    var response =
        send(
            "POST",
            "/api/v1/participations/" + enrolled.participationId() + "/approve",
            professorA(),
            null);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    return enrolled;
  }

  private HttpResponse<String> heartbeat(
      Enrolled enrolled, long lastSequence, int blacklistVersion, boolean hasCredentials)
      throws Exception {
    return send(
        "POST",
        "/api/v1/connections/" + enrolled.connectionId() + "/heartbeat",
        enrolled.participant().token(),
        heartbeatBody(lastSequence, blacklistVersion, hasCredentials));
  }

  private static String heartbeatBody(
      long lastSequence, int blacklistVersion, boolean hasCredentials) {
    return "{\"last_sequence\":%d,\"blacklist_version\":%d,\"has_credentials\":%b}"
        .formatted(lastSequence, blacklistVersion, hasCredentials);
  }

  private JWKSet jwks() throws Exception {
    var response = send("GET", "/.well-known/jwks.json", null, null);
    assertThat(response.statusCode()).isEqualTo(200);
    return JWKSet.parse(response.body());
  }

  /** ES256 destacado (R ‖ S), como o cliente confere a blacklist. */
  private static boolean verify(JWKSet jwks, byte[] content, String signature) throws Exception {
    ECKey key = jwks.getKeys().getFirst().toECKey();
    var verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
    verifier.initVerify(key.toECPublicKey());
    verifier.update(content);
    return verifier.verify(Base64.getUrlDecoder().decode(signature));
  }

  private static byte[] signedBytes(JsonNode version, JsonNode items) {
    return canonicalBytes(version.asInt(), tree(items));
  }

  private static byte[] canonicalBytes(int version, Object items) {
    var content = new LinkedHashMap<String, Object>();
    content.put("version", version);
    content.put("items", items);
    return CanonicalJson.serialize(content).getBytes(StandardCharsets.UTF_8);
  }

  /** Árvore de {@link java.util.Map} e {@link List}, como o cliente lê o JSON recebido. */
  @SuppressWarnings("unchecked")
  private static List<Object> tree(JsonNode node) {
    return JSON.readValue(node.toString(), List.class);
  }

  private static List<String> names(JsonNode items) {
    var names = new java.util.ArrayList<String>();
    items.forEach(item -> names.add(item.path("name").asString()));
    return names;
  }

  private static com.nimbusds.jwt.JWTClaimsSet claims(String token) throws Exception {
    return SignedJWT.parse(token).getJWTClaimsSet();
  }

  private static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  /** Recua o último heartbeat, o início da sessão e a aprovação. */
  private void ageConnection(Enrolled enrolled, Duration age) {
    var past = now().minus(age);
    setTimes(enrolled, past, past);
  }

  private void setTimes(Enrolled enrolled, Instant lastSeen, Instant startAndApproval) {
    jdbc.update(
        "UPDATE conexoes SET visto_por_ultimo_em = ? WHERE id = ?::uuid",
        Timestamp.from(lastSeen),
        enrolled.connectionId());
    jdbc.update(
        "UPDATE participacoes SET verificado_em = ? WHERE id = ?::uuid",
        Timestamp.from(startAndApproval),
        enrolled.participationId());
    jdbc.update(
        "UPDATE sessoes_avaliacao SET iniciado_em = ? WHERE id ="
            + " (SELECT sessao_id FROM participacoes WHERE id = ?::uuid) AND iniciado_em IS NOT"
            + " NULL",
        Timestamp.from(startAndApproval),
        enrolled.participationId());
  }

  private Map<String, Object> connectionRow(String id) {
    return jdbc.queryForMap(
        "SELECT status_conexao::text AS status_conexao, visto_por_ultimo_em, encerrado_em"
            + " FROM conexoes WHERE id = ?::uuid",
        id);
  }

  private String participationStatus(String id) {
    return jdbc.queryForObject(
        "SELECT status_participacao::text FROM participacoes WHERE id = ?::uuid", String.class, id);
  }

  private Map<String, Object> versionRow(String sessionId, int version) {
    return jdbc.queryForMap(
        "SELECT conteudo::text AS conteudo, assinatura FROM versoes_blacklist_sessao"
            + " WHERE sessao_id = ?::uuid AND versao = ?",
        sessionId,
        version);
  }

  private List<Map<String, Object>> serverEvents(String connectionId, String type) {
    return jdbc.queryForList(
        "SELECT id, origem::text AS origem, classificacao::text AS classificacao,"
            + " numero_sequencia, assinatura, item_blacklist, ocorrido_em,"
            + " dados_evento::text AS dados_evento FROM eventos"
            + " WHERE conexao_id = ?::uuid AND tipo_evento = ? ORDER BY recebido_em",
        connectionId,
        type);
  }

  private static String professorA() {
    return token(
        TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, "Professor A", "professor");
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
}
