package br.edu.argos.sessions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.sessions.api.SessaoEncerrada;
import br.edu.argos.sessions.api.SessionAccessCodes;
import br.edu.argos.sessions.api.SessionClosure;
import br.edu.argos.sessions.domain.AccessCode;
import br.edu.argos.sessions.usecases.CloseExpiredSessionsUseCase;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestUsers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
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
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/**
 * Casos oficiais da T13 (SPEC-011, seção 9) com a aplicação completa: PostgreSQL 16.6 via
 * Testcontainers, V1 a V3 pelo Flyway, servidor HTTP real e tokens do emissor OIDC falso. Os dados
 * são sintéticos. A tarefa agendada roda de hora em hora neste teste, para que o encerramento
 * automático só aconteça quando o teste chama o caso de uso com o instante escolhido.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
@Import(SessionsApiIntegrationTest.EndedSessions.class)
class SessionsApiIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  static final String SYSTEM_PRESET_NO_AI = "ca7a1060-0000-4000-8000-000000000901";
  static final String SYSTEM_PRESET_NO_AI_NO_CHAT = "ca7a1060-0000-4000-8000-000000000902";
  static final String CHATGPT_SITE = "ca7a1060-0000-4000-8000-000000000201";
  static final String REMOTE_ACCESS_SIGNAL = "ca7a1060-0000-4000-8000-000000000402";
  static final int GENERAL_SIGNALS = 14;
  static final int NO_AI_ITEMS = 31;
  static final int NO_AI_NO_CHAT_ITEMS = 43;

  private static final HttpClient CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

  @LocalServerPort private int port;

  @Autowired private JdbcTemplate jdbc;
  @Autowired private SessionAccessCodes accessCodes;
  @Autowired private CloseExpiredSessionsUseCase closeExpired;
  @Autowired private EndedSessions ended;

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

  /** Ouvinte de teste: guarda cada {@link SessaoEncerrada} publicado. */
  @TestConfiguration(proxyBeanMethods = false)
  static class EndedSessions {

    final List<SessaoEncerrada> events = new CopyOnWriteArrayList<>();

    @Bean
    EndedSessionsListener endedSessionsListener() {
      return new EndedSessionsListener(events);
    }

    List<SessaoEncerrada> of(String sessionId) {
      return events.stream()
          .filter(event -> event.sessionId().toString().equals(sessionId))
          .toList();
    }
  }

  record EndedSessionsListener(List<SessaoEncerrada> events) {

    @EventListener
    void on(SessaoEncerrada event) {
      events.add(event);
    }
  }

  @BeforeEach
  void noExpiredSessionsLeftByOtherTests() {
    // Cada teste parte sem sessões vencidas de outro teste, para o CT-019 contar só as suas.
    jdbc.update(
        "UPDATE sessoes_avaliacao SET horario_limite = now() + interval '3 hours'"
            + " WHERE status <> 'finalizada' AND horario_limite <= now() + interval '5 minutes'");
  }

  @Test
  @DisplayName("CT-012 e TRN-19 — sessão criada com código e versão 1 = preset + sinais gerais")
  void ct012CriarSessaoValida() throws Exception {
    var deadline = inHours(2);
    var response = createSession(professorA(), SYSTEM_PRESET_NO_AI, deadline);

    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    var body = json(response);
    var id = body.path("id").asString();
    assertThat(response.headers().firstValue("Location")).hasValue("/api/v1/sessions/" + id);
    assertThat(body.path("status").asString()).isEqualTo("created");
    assertThat(body.path("title").asString()).isEqualTo("Prova 1 de Programação");
    assertThat(body.path("class_group").asString()).isEqualTo("INF3A");
    assertThat(body.path("description").asString()).isEqualTo("Avaliação sintética.");
    assertThat(Instant.parse(body.path("deadline").asString())).isEqualTo(deadline);
    assertThat(body.path("preset_id").asString()).isEqualTo(SYSTEM_PRESET_NO_AI);
    assertThat(body.path("blacklist_version").asInt()).isEqualTo(1);
    assertThat(body.path("teacher").path("name").asString()).isEqualTo("Professor A");
    var code = body.path("code").asString();
    assertThat(code).hasSize(6).matches("[" + AccessCode.ALPHABET + "]{6}");

    // O banco guarda só o SHA-256 do código normalizado (PT-PD-18).
    var row = sessionRow(id);
    assertThat(row.get("status")).isEqualTo("criada");
    assertThat(row.get("codigo_acesso_hash")).isEqualTo(sha256Hex(code)).isNotEqualTo(code);
    assertThat(row.get("blacklist_versao_atual")).isEqualTo(1);

    // O código em texto só aparece na criação e na troca (API-Q-12).
    var read = send("GET", "/api/v1/sessions/" + id, professorA(), null);
    assertThat(read.statusCode()).isEqualTo(200);
    assertThat(json(read).has("code")).isFalse();
    assertThat(json(read).path("closure_type").isMissingNode()).isTrue();

    // TRN-19: o preset não tem acesso remoto, e o sinal geral está na blacklist da sessão.
    var content = blacklist(id, 1);
    assertThat(content.path("version").asInt()).isEqualTo(1);
    var items = content.path("items");
    assertThat(items).hasSize(NO_AI_ITEMS + GENERAL_SIGNALS);
    var remote = byId(items, REMOTE_ACCESS_SIGNAL);
    assertThat(remote.path("category").asString()).isEqualTo("general_signal");
    assertThat(remote.path("source").asString()).isEqualTo("catalog");
    assertThat(texts(remote.path("rules").path("process_names"))).contains("AnyDesk.exe");
    assertThat(byId(items, CHATGPT_SITE).path("category").asString()).isEqualTo("site");
    assertThat(categories(items).stream().filter("general_signal"::equals)).hasSize(14);
    assertThat(signature(id, 1)).isEmpty();
  }

  @Test
  @DisplayName("TRN-19 — itens livres viram regras e sinais gerais não se repetem")
  void trn19ItensLivresESinaisSemRepeticao() throws Exception {
    var preset =
        createPreset(
            professorA(),
            "Preset da sessão",
            "{\"catalog_item_id\":\"" + REMOTE_ACCESS_SIGNAL + "\"}",
            "{\"free_item\":{\"type\":\"program\",\"value\":\"iaexemplo.exe\"}}",
            "{\"free_item\":{\"type\":\"domain_url\",\"value\":\"ia.exemplo.invalid\"}}",
            "{\"free_item\":{\"type\":\"domain_url\",\"value\":\"https://ia.exemplo.invalid/chat\"}}",
            "{\"free_item\":{\"type\":\"domain_url\",\"value\":\"http://www.prova.exemplo.invalid/a/#b\"}}",
            "{\"free_item\":{\"type\":\"domain_url\",\"value\":\"https://WWW.outro.exemplo.invalid/\"}}");

    var id = json(createSession(professorA(), preset, inHours(1))).path("id").asString();

    var items = blacklist(id, 1).path("items");
    assertThat(items).hasSize(5 + GENERAL_SIGNALS);
    assertThat(ids(items).stream().filter(REMOTE_ACCESS_SIGNAL::equals)).hasSize(1);
    var free = new ArrayList<String>();
    for (var item : items) {
      if (item.path("source").asString().equals("free")) {
        free.add(
            item.path("category").asString()
                + "|"
                + item.path("name").asString()
                + "|"
                + item.path("rules"));
      }
    }
    // O site vira regra como o navegador mostra o endereço (SPEC-009 do argos-client, D-03); o
    // nome fica como foi digitado.
    assertThat(free)
        .containsExactlyInAnyOrder(
            "program|iaexemplo.exe|{\"process_names\":[\"iaexemplo.exe\"]}",
            "site|https://ia.exemplo.invalid/chat|{\"urls\":[\"ia.exemplo.invalid/chat\"]}",
            "site|ia.exemplo.invalid|{\"domains\":[\"ia.exemplo.invalid\"]}",
            "site|http://www.prova.exemplo.invalid/a/#b|{\"urls\":[\"prova.exemplo.invalid/a\"]}",
            "site|https://WWW.outro.exemplo.invalid/|{\"domains\":[\"outro.exemplo.invalid\"]}");
  }

  @Test
  @DisplayName("CT-013 — criação impedida sem horário-limite, sem preset ou fora do limite")
  void ct013CriarSessaoSemCampoObrigatorio() throws Exception {
    var before = sessionCount();
    var deadline = inHours(1);

    var noDeadline =
        send(
            "POST",
            "/api/v1/sessions",
            professorA(),
            "{\"title\":\"P\",\"class_group\":\"T\",\"preset_id\":\""
                + SYSTEM_PRESET_NO_AI
                + "\"}");
    var noPreset =
        send(
            "POST",
            "/api/v1/sessions",
            professorA(),
            "{\"title\":\"P\",\"class_group\":\"T\",\"deadline\":\"" + deadline + "\"}");
    var tooLate = createSession(professorA(), SYSTEM_PRESET_NO_AI, inHours(4).plusSeconds(60));
    var unknownPreset = createSession(professorA(), UUID.randomUUID().toString(), deadline);
    var deletedPreset = createPreset(professorA(), "Será excluído");
    assertThat(send("DELETE", "/api/v1/presets/" + deletedPreset, professorA(), null).statusCode())
        .isEqualTo(204);
    var deleted = createSession(professorA(), deletedPreset, deadline);

    assertThat(noDeadline.statusCode()).isEqualTo(400);
    assertThat(errors(noDeadline)).containsExactly(error("deadline", "não deve ser nulo"));
    assertThat(noPreset.statusCode()).isEqualTo(400);
    assertThat(errors(noPreset)).containsExactly(error("preset_id", "não deve ser nulo"));
    assertThat(tooLate.statusCode()).isEqualTo(400);
    assertThat(errors(tooLate))
        .containsExactly(
            error("deadline", "o horário-limite deve ser no máximo 4 h depois do início"));
    assertThat(unknownPreset.statusCode()).isEqualTo(422);
    assertThat(errors(unknownPreset))
        .containsExactly(error("preset_id", "preset inexistente ou excluído"));
    assertThat(deleted.statusCode()).isEqualTo(422);
    assertThat(sessionCount()).isEqualTo(before);

    // Exatamente 4 h depois do início é aceito (PT-PD-14).
    assertThat(createSession(professorA(), SYSTEM_PRESET_NO_AI, inHours(4).minusSeconds(5)))
        .extracting(HttpResponse::statusCode)
        .isEqualTo(201);
  }

  @Test
  @DisplayName("CT-014 — código aceito até o encerramento, com normalização")
  void ct014ValidadeDoCodigo() throws Exception {
    var created = json(createSession(professorA(), SYSTEM_PRESET_NO_AI, inHours(2)));
    var id = UUID.fromString(created.path("id").asString());
    var code = created.path("code").asString();
    var typed = " " + code.substring(0, 3).toLowerCase() + " " + code.substring(3) + " ";

    assertThat(accessCodes.findOpenSessionByCode(code)).hasValue(id);
    assertThat(accessCodes.findOpenSessionByCode(typed)).hasValue(id);

    assertThat(send("POST", "/api/v1/sessions/" + id + "/start", professorA(), null).statusCode())
        .isEqualTo(200);
    assertThat(accessCodes.findOpenSessionByCode(code)).hasValue(id);

    assertThat(send("POST", "/api/v1/sessions/" + id + "/end", professorA(), null).statusCode())
        .isEqualTo(200);
    assertThat(accessCodes.findOpenSessionByCode(code)).isEmpty();
    assertThat(accessCodes.findOpenSessionByCode("   ")).isEmpty();
  }

  @Test
  @DisplayName("CT-015 — novo código aceito e o anterior recusado")
  void ct015TrocarCodigo() throws Exception {
    var created = json(createSession(professorA(), SYSTEM_PRESET_NO_AI, inHours(2)));
    var id = created.path("id").asString();
    var oldCode = created.path("code").asString();

    var response = send("POST", "/api/v1/sessions/" + id + "/code", professorA(), null);

    assertThat(response.statusCode()).isEqualTo(200);
    var newCode = json(response).path("code").asString();
    assertThat(newCode).hasSize(6).isNotEqualTo(oldCode);
    assertThat(accessCodes.findOpenSessionByCode(newCode)).hasValue(UUID.fromString(id));
    assertThat(accessCodes.findOpenSessionByCode(oldCode)).isEmpty();
    var generatedAt = Instant.parse(json(response).path("generated_at").asString());
    assertThat(
            Instant.parse(
                json(send("GET", "/api/v1/sessions/" + id, professorA(), null))
                    .path("code_generated_at")
                    .asString()))
        .isEqualTo(generatedAt);
    assertThat(sessionRow(id).get("codigo_acesso_hash")).isEqualTo(sha256Hex(newCode));
  }

  @Test
  @DisplayName("CT-016 — iniciar a sessão criada")
  void ct016IniciarSessao() throws Exception {
    var id = createdSessionId(professorA(), inHours(2));

    var response = send("POST", "/api/v1/sessions/" + id + "/start", professorA(), null);

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(json(response).path("status").asString()).isEqualTo("in_progress");
    assertThat(json(response).path("started_at").isMissingNode()).isFalse();
    assertThat(sessionRow(id).get("status")).isEqualTo("em_andamento");
    assertThat(send("POST", "/api/v1/sessions/" + id + "/start", professorA(), null).statusCode())
        .isEqualTo(409);
  }

  @Test
  @DisplayName("CT-016 — não inicia com o horário-limite vencido")
  void ct016NaoIniciaComHorarioVencido() throws Exception {
    var id = createdSessionId(professorA(), inHours(2));
    jdbc.update(
        "UPDATE sessoes_avaliacao SET horario_limite = now() - interval '1 minute' WHERE id = ?::uuid",
        id);

    var response = send("POST", "/api/v1/sessions/" + id + "/start", professorA(), null);

    assertThat(response.statusCode()).isEqualTo(409);
    assertThat(json(response).path("detail").asString()).contains("horário-limite já passou");
    jdbc.update(
        "UPDATE sessoes_avaliacao SET status = 'finalizada', tipo_encerramento = 'professor',"
            + " finalizado_em = now() WHERE id = ?::uuid",
        id);
  }

  @Test
  @DisplayName("CT-018 e TRN-07 — encerrar pelo professor publica SessaoEncerrada uma vez")
  void ct018EncerrarPeloProfessor() throws Exception {
    var id = createdSessionId(professorA(), inHours(2));
    send("POST", "/api/v1/sessions/" + id + "/start", professorA(), null);

    var response = send("POST", "/api/v1/sessions/" + id + "/end", professorA(), null);

    assertThat(response.statusCode()).isEqualTo(200);
    var body = json(response);
    assertThat(body.path("status").asString()).isEqualTo("finished");
    assertThat(body.path("closure_type").asString()).isEqualTo("teacher");
    var endedAt = Instant.parse(body.path("ended_at").asString());
    var row = sessionRow(id);
    assertThat(row.get("status")).isEqualTo("finalizada");
    assertThat(row.get("tipo_encerramento")).isEqualTo("professor");
    assertThat(ended.of(id)).hasSize(1);
    var event = ended.of(id).getFirst();
    assertThat(event.sessionId()).isEqualTo(UUID.fromString(id));
    assertThat(event.closure()).isEqualTo(SessionClosure.TEACHER);
    assertThat(event.endedAt()).isEqualTo(endedAt);
    assertThat(event.endedBy()).isEqualTo(row.get("professor_id"));
    assertThat(event.eventId()).isNotNull();

    // TRN-07: a finalização encerra a autorização; nenhuma operação de condução é aceita.
    for (var path : List.of("/end", "/start", "/code")) {
      assertThat(send("POST", "/api/v1/sessions/" + id + path, professorA(), null).statusCode())
          .as(path)
          .isEqualTo(409);
    }
    assertThat(
            send(
                    "PATCH",
                    "/api/v1/sessions/" + id + "/deadline",
                    professorA(),
                    "{\"deadline\":\"" + inHours(1) + "\"}")
                .statusCode())
        .isEqualTo(409);
    assertThat(
            send(
                    "PATCH",
                    "/api/v1/sessions/" + id,
                    professorA(),
                    "{\"preset_id\":\"" + SYSTEM_PRESET_NO_AI + "\"}")
                .statusCode())
        .isEqualTo(409);
    assertThat(ended.of(id)).hasSize(1);
  }

  @Test
  @DisplayName("CT-018 — encerrar a sessão criada cancela e libera o código")
  void ct018EncerrarSessaoCriada() throws Exception {
    var created = json(createSession(professorA(), SYSTEM_PRESET_NO_AI, inHours(2)));
    var id = created.path("id").asString();

    var response = send("POST", "/api/v1/sessions/" + id + "/end", professorA(), null);

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(json(response).path("started_at").isMissingNode()).isTrue();
    assertThat(accessCodes.findOpenSessionByCode(created.path("code").asString())).isEmpty();
  }

  @Test
  @DisplayName("CT-019 e TRN-07 — encerramento automático no horário-limite")
  void ct019EncerramentoAutomatico() throws Exception {
    var inProgress = createdSessionId(professorA(), inHours(2));
    send("POST", "/api/v1/sessions/" + inProgress + "/start", professorA(), null);
    var neverStarted = createdSessionId(professorA(), inHours(2));
    var running = createdSessionId(professorA(), inHours(2));
    send("POST", "/api/v1/sessions/" + running + "/start", professorA(), null);
    var deadline = Instant.now().minusSeconds(30).truncatedTo(ChronoUnit.MICROS);
    for (var id : List.of(inProgress, neverStarted)) {
      jdbc.update(
          "UPDATE sessoes_avaliacao SET horario_limite = ? WHERE id = ?::uuid",
          Timestamp.from(deadline),
          id);
    }

    var closed = closeExpired.execute(Instant.now());

    assertThat(closed).isEqualTo(2);
    for (var id : List.of(inProgress, neverStarted)) {
      var row = sessionRow(id);
      assertThat(row.get("status")).as(id).isEqualTo("finalizada");
      assertThat(row.get("tipo_encerramento")).isEqualTo("horario_limite");
      assertThat(((Timestamp) row.get("finalizado_em")).toInstant()).isEqualTo(deadline);
      assertThat(ended.of(id)).hasSize(1);
      var event = ended.of(id).getFirst();
      assertThat(event.sessionId()).isEqualTo(UUID.fromString(id));
      assertThat(event.closure()).isEqualTo(SessionClosure.DEADLINE);
      assertThat(event.endedAt()).isEqualTo(deadline);
      assertThat(event.endedBy()).isNull();
      assertThat(event.eventId()).isNotNull();
    }
    var read = json(send("GET", "/api/v1/sessions/" + inProgress, professorA(), null));
    assertThat(read.path("status").asString()).isEqualTo("finished");
    assertThat(read.path("closure_type").asString()).isEqualTo("deadline");
    assertThat(sessionRow(running).get("status")).isEqualTo("em_andamento");

    // Uma segunda execução não encerra de novo nem publica outro evento.
    assertThat(closeExpired.execute(Instant.now())).isZero();
    assertThat(ended.of(inProgress)).hasSize(1);
  }

  @Test
  @DisplayName("Horário-limite alterado dentro de 4 h do início (PT-PD-14, RF-14)")
  void alterarHorarioLimite() throws Exception {
    var id = createdSessionId(professorA(), inHours(1));
    var created = inHours(3);

    var beforeStart =
        send(
            "PATCH",
            "/api/v1/sessions/" + id + "/deadline",
            professorA(),
            "{\"deadline\":\"" + created + "\"}");
    assertThat(beforeStart.statusCode()).isEqualTo(200);
    assertThat(Instant.parse(json(beforeStart).path("deadline").asString())).isEqualTo(created);

    var started = json(send("POST", "/api/v1/sessions/" + id + "/start", professorA(), null));
    var startedAt = Instant.parse(started.path("started_at").asString());
    var limit = startedAt.plus(Duration.ofHours(4)).truncatedTo(ChronoUnit.SECONDS);

    var atLimit =
        send(
            "PATCH",
            "/api/v1/sessions/" + id + "/deadline",
            professorA(),
            "{\"deadline\":\"" + limit + "\"}");
    var beyond =
        send(
            "PATCH",
            "/api/v1/sessions/" + id + "/deadline",
            professorA(),
            "{\"deadline\":\"" + limit.plusSeconds(60) + "\"}");
    var past =
        send(
            "PATCH",
            "/api/v1/sessions/" + id + "/deadline",
            professorA(),
            "{\"deadline\":\"" + Instant.now().minusSeconds(60) + "\"}");

    assertThat(atLimit.statusCode()).isEqualTo(200);
    assertThat(beyond.statusCode()).isEqualTo(400);
    assertThat(errors(beyond))
        .containsExactly(
            error("deadline", "o horário-limite deve ser no máximo 4 h depois do início"));
    assertThat(past.statusCode()).isEqualTo(400);
    assertThat(((Timestamp) sessionRow(id).get("horario_limite")).toInstant()).isEqualTo(limit);
  }

  @Test
  @DisplayName("DER-009 e PD-08 — troca de preset grava a versão 2; editar o preset não muda")
  void der009TrocaDePresetGravaNovaVersao() throws Exception {
    var preset =
        createPreset(
            professorA(),
            "Preset para editar",
            "{\"free_item\":{\"type\":\"program\",\"value\":\"antes.exe\"}}");
    var id = createdSessionId(professorA(), inHours(2));

    var response =
        send("PATCH", "/api/v1/sessions/" + id, professorA(), "{\"preset_id\":\"" + preset + "\"}");

    assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    assertThat(json(response).path("blacklist_version").asInt()).isEqualTo(2);
    assertThat(json(response).path("preset_id").asString()).isEqualTo(preset);
    assertThat(sessionRow(id).get("blacklist_versao_atual")).isEqualTo(2);
    assertThat(blacklist(id, 1).path("items")).hasSize(NO_AI_NO_CHAT_ITEMS + GENERAL_SIGNALS);
    var version2 = blacklist(id, 2);
    assertThat(version2.path("version").asInt()).isEqualTo(2);
    assertThat(names(version2.path("items"))).contains("antes.exe");

    // PD-08: editar o preset depois não muda a cópia guardada pela sessão.
    var edit =
        send(
            "PUT",
            "/api/v1/presets/" + preset,
            professorA(),
            "{\"name\":\"Editado\",\"items\":[{\"free_item\":{\"type\":\"program\","
                + "\"value\":\"depois.exe\"}}]}");
    assertThat(edit.statusCode()).isEqualTo(200);
    assertThat(blacklist(id, 2)).isEqualTo(version2);

    // Preset excluído: 422; depois do início: 409.
    var deleted = createPreset(professorA(), "Excluído");
    send("DELETE", "/api/v1/presets/" + deleted, professorA(), null);
    assertThat(
            send("PATCH", "/api/v1/sessions/" + id, professorA(), presetBody(deleted)).statusCode())
        .isEqualTo(422);
    send("POST", "/api/v1/sessions/" + id + "/start", professorA(), null);
    assertThat(
            send("PATCH", "/api/v1/sessions/" + id, professorA(), presetBody(SYSTEM_PRESET_NO_AI))
                .statusCode())
        .isEqualTo(409);
    assertThat(versionCount(id)).isEqualTo(2);

    // DER-009: (sessao_id, versao) único.
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO versoes_blacklist_sessao"
                        + " (id, sessao_id, versao, conteudo, assinatura, criado_em)"
                        + " VALUES (?, ?::uuid, 2, '{}', '', now())",
                    UUID.randomUUID(),
                    id))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uq_versoes_blacklist_sessao_versao");
  }

  @Test
  @DisplayName("DER-003 — código único só entre sessões não finalizadas")
  void der003CodigoUnicoEntreNaoFinalizadas() throws Exception {
    var first = json(createSession(professorA(), SYSTEM_PRESET_NO_AI, inHours(2)));
    var second = json(createSession(professorA(), SYSTEM_PRESET_NO_AI, inHours(2)));
    var firstId = first.path("id").asString();
    var hash = sha256Hex(first.path("code").asString());
    assertThat(sessionRow(second.path("id").asString()).get("codigo_acesso_hash"))
        .isNotEqualTo(hash);

    // Outra sessão aberta com o mesmo código (inclusive digitado de outro jeito) é impedida.
    var professor = (UUID) sessionRow(firstId).get("professor_id");
    assertThatThrownBy(
            () ->
                insertSession(
                    professor, sha256Hex(" " + first.path("code").asString().toLowerCase())))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uq_sessoes_avaliacao_codigo_nao_finalizada");

    // Depois de finalizada, o código pode voltar a ser usado.
    send("POST", "/api/v1/sessions/" + firstId + "/end", professorA(), null);
    insertSession(professor, hash);
  }

  @Test
  @DisplayName("CT-069, CT-092, TRN-11 e TRN-12 — dono real da sessão")
  void donoRealDaSessao() throws Exception {
    var id = createdSessionId(professorA(), inHours(2));
    var deadline = "{\"deadline\":\"" + inHours(1) + "\"}";

    assertThat(send("GET", "/api/v1/sessions/" + id, professorB(), null).statusCode())
        .isEqualTo(403);
    assertThat(send("POST", "/api/v1/sessions/" + id + "/start", professorB(), null).statusCode())
        .isEqualTo(403);
    assertThat(send("POST", "/api/v1/sessions/" + id + "/code", professorB(), null).statusCode())
        .isEqualTo(403);
    assertThat(
            send("PATCH", "/api/v1/sessions/" + id + "/deadline", professorB(), deadline)
                .statusCode())
        .isEqualTo(403);
    var read = send("GET", "/api/v1/sessions/" + id, coordinator(), null);
    assertThat(read.statusCode()).isEqualTo(200);
    assertThat(read.body()).doesNotContain("\"code\"");
    for (var path : List.of("/start", "/end", "/code")) {
      assertThat(send("POST", "/api/v1/sessions/" + id + path, coordinator(), null).statusCode())
          .as(path)
          .isEqualTo(403);
    }
    assertThat(
            send("PATCH", "/api/v1/sessions/" + id, coordinator(), presetBody(SYSTEM_PRESET_NO_AI))
                .statusCode())
        .isEqualTo(403);
    assertThat(sessionRow(id).get("status")).isEqualTo("criada");
    assertThat(
            send("GET", "/api/v1/sessions/" + UUID.randomUUID(), professorA(), null).statusCode())
        .isEqualTo(404);
  }

  @Test
  @DisplayName("GET /sessions lista só as sessões do usuário, das mais recentes às mais antigas")
  void listarSomenteAsProprias() throws Exception {
    var older = createdSessionId(professorB(), inHours(2));
    var newer = createdSessionId(professorB(), inHours(2));
    send("POST", "/api/v1/sessions/" + newer + "/start", professorB(), null);
    var ofA = createdSessionId(professorA(), inHours(2));

    var all = json(send("GET", "/api/v1/sessions?size=200", professorB(), null));
    var started =
        json(send("GET", "/api/v1/sessions?status=in_progress&size=200", professorB(), null));
    var none = json(send("GET", "/api/v1/sessions", coordinator(), null));

    var allIds = ids(all.path("items"));
    assertThat(allIds).contains(older, newer).doesNotContain(ofA);
    assertThat(allIds.indexOf(newer)).isLessThan(allIds.indexOf(older));
    assertThat(all.path("total_items").asLong()).isEqualTo(allIds.size());
    assertThat(ids(started.path("items"))).contains(newer).doesNotContain(older);
    assertThat(none.path("items")).isEmpty();
    assertThat(none.path("total_items").asLong()).isZero();
  }

  private HttpResponse<String> createSession(String token, String presetId, Instant deadline)
      throws Exception {
    return send(
        "POST",
        "/api/v1/sessions",
        token,
        """
        {"title":"Prova 1 de Programação","class_group":"INF3A",
         "description":"Avaliação sintética.","deadline":"%s","preset_id":"%s"}
        """
            .formatted(deadline, presetId));
  }

  private String createdSessionId(String token, Instant deadline) throws Exception {
    var response = createSession(token, SYSTEM_PRESET_NO_AI_NO_CHAT, deadline);
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    return json(response).path("id").asString();
  }

  private String createPreset(String token, String name, String... items) throws Exception {
    var response =
        send(
            "POST",
            "/api/v1/presets",
            token,
            "{\"name\":\"" + name + "\",\"items\":[" + String.join(",", items) + "]}");
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    return json(response).path("id").asString();
  }

  private void insertSession(UUID professorId, String codeHash) {
    jdbc.update(
        """
        INSERT INTO sessoes_avaliacao (id, professor_id, preset_id, titulo_avaliacao, turma,
            status, horario_limite, codigo_acesso_hash, codigo_acesso_gerado_em,
            blacklist_versao_atual, criado_em)
        VALUES (?, ?, ?::uuid, 'Avaliação exemplo', 'Turma exemplo', 'criada',
            now() + interval '2 hours', ?, now(), 1, now())
        """,
        UUID.randomUUID(),
        professorId,
        SYSTEM_PRESET_NO_AI,
        codeHash);
  }

  private Map<String, Object> sessionRow(String id) {
    return jdbc.queryForMap(
        """
        SELECT status::text AS status, tipo_encerramento::text AS tipo_encerramento,
            codigo_acesso_hash, blacklist_versao_atual, horario_limite, finalizado_em,
            professor_id
        FROM sessoes_avaliacao WHERE id = ?::uuid
        """,
        id);
  }

  private JsonNode blacklist(String sessionId, int version) {
    return ApiHttpTest.json(
        jdbc.queryForObject(
            "SELECT conteudo::text FROM versoes_blacklist_sessao"
                + " WHERE sessao_id = ?::uuid AND versao = ?",
            String.class,
            sessionId,
            version));
  }

  private String signature(String sessionId, int version) {
    return jdbc.queryForObject(
        "SELECT assinatura FROM versoes_blacklist_sessao WHERE sessao_id = ?::uuid AND versao = ?",
        String.class,
        sessionId,
        version);
  }

  private int versionCount(String sessionId) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM versoes_blacklist_sessao WHERE sessao_id = ?::uuid",
        Integer.class,
        sessionId);
  }

  private int sessionCount() {
    return jdbc.queryForObject("SELECT count(*) FROM sessoes_avaliacao", Integer.class);
  }

  private static Instant inHours(int hours) {
    return Instant.now().plus(Duration.ofHours(hours)).truncatedTo(ChronoUnit.SECONDS);
  }

  private static String presetBody(String presetId) {
    return "{\"preset_id\":\"" + presetId + "\"}";
  }

  /** SHA-256 calculado aqui, sem a classe de produção, do código normalizado. */
  private static String sha256Hex(String code) throws Exception {
    var normalized = code.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    var digest = MessageDigest.getInstance("SHA-256");
    return HexFormat.of().formatHex(digest.digest(normalized.getBytes(StandardCharsets.UTF_8)));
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
        TestUsers.COORDINATOR,
        TestUsers.COORDINATOR_REGISTRATION,
        "Coordenador Teste",
        "coordenador");
  }

  private static String token(String subject, String registration, String name, String role) {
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
            .header("Authorization", "Bearer " + token)
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body));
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
    throw new AssertionError("Id ausente: " + id);
  }

  private static List<String> ids(JsonNode array) {
    var ids = new ArrayList<String>();
    array.forEach(node -> ids.add(node.path("id").asString()));
    return ids;
  }

  private static List<String> names(JsonNode array) {
    var names = new ArrayList<String>();
    array.forEach(node -> names.add(node.path("name").asString()));
    return names;
  }

  private static List<String> categories(JsonNode array) {
    var categories = new ArrayList<String>();
    array.forEach(node -> categories.add(node.path("category").asString()));
    return categories;
  }

  private static List<String> texts(JsonNode array) {
    var texts = new ArrayList<String>();
    array.forEach(node -> texts.add(node.asString()));
    return texts;
  }

  private static Map<String, String> error(String field, String message) {
    return Map.of("field", field, "message", message);
  }

  private static List<Map<String, String>> errors(HttpResponse<String> response) {
    var errors = new ArrayList<Map<String, String>>();
    json(response)
        .path("errors")
        .forEach(
            error ->
                errors.add(
                    error(error.path("field").asString(), error.path("message").asString())));
    return errors;
  }
}
