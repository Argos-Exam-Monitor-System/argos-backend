package br.edu.argos.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.edu.argos.participation.api.IngressoSolicitado;
import br.edu.argos.participation.api.ParticipanteAprovado;
import br.edu.argos.participation.api.ParticipanteRecusado;
import br.edu.argos.participation.api.ParticipanteSaiu;
import br.edu.argos.reports.ports.ReportQueue;
import br.edu.argos.sessions.api.SessaoCriada;
import br.edu.argos.sessions.api.SessaoEncerrada;
import br.edu.argos.sessions.api.SessionClosure;
import br.edu.argos.sessions.domain.SessionDraft;
import br.edu.argos.sessions.usecases.CloseExpiredSessionsUseCase;
import br.edu.argos.sessions.usecases.CreateSessionUseCase;
import br.edu.argos.sessions.usecases.EndSessionUseCase;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestDatabase;
import br.edu.argos.support.TestUsers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;

/** PostgreSQL real, Flyway, HTTP com OIDC assinado e registry real. Sem mocks de persistência. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class AuditIntegrationTest {
  @Container static final TestDatabase POSTGRES = new TestDatabase();

  static final String PRESET = "ca7a1060-0000-4000-8000-000000000901";
  static final String COORDINATOR_REGISTRATION = "00900003";
  static final Instant ORIGINAL = Instant.parse("2026-12-05T12:00:00.123456Z");
  static final AtomicInteger REGISTRATIONS = new AtomicInteger(92_000_000);
  static final HttpClient CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

  @LocalServerPort int port;
  @Autowired JdbcTemplate jdbc;
  @Autowired ApplicationEventPublisher events;
  @Autowired PlatformTransactionManager transactions;
  @Autowired IncompleteEventPublications incomplete;
  @Autowired CreateSessionUseCase createSession;
  @Autowired EndSessionUseCase endSession;
  @Autowired CloseExpiredSessionsUseCase closeExpired;

  /**
   * Este teste não tem RabbitMQ: a publicação em {@code api.relatorios.gerar} da T27 vira mock,
   * para que a pendência medida seja a da auditoria (SPEC-022; o fluxo real está em {@code
   * ReportsApiIntegrationTest}).
   */
  @MockitoBean ReportQueue reportQueue;

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    registry.add(ApiHttpTest.EVENT_CONSUMER_STARTUP_PROPERTY, () -> "false");
    registry.add("argos.sessions.deadline-check-interval", () -> "PT1H");
  }

  record Session(UUID id, String code) {}

  record Fixture(
      UUID author, UUID participant, UUID session, UUID participation, UUID connection) {}

  @ParameterizedTest
  @ValueSource(strings = {"professor", "coordenador"})
  void sessionCreationAuditsTheAuthenticatedAuthorAndIsQueryable(String role) throws Exception {
    var subject = role.equals("professor") ? TestUsers.PROFESSOR_A : TestUsers.COORDINATOR;
    var registration =
        role.equals("professor") ? TestUsers.PROFESSOR_A_REGISTRATION : COORDINATOR_REGISTRATION;
    var response = send("POST", "/api/v1/sessions", token(subject, role), sessionRequest(PRESET));
    assertStatus(response, 201);
    var created = json(response);
    var sessionId = UUID.fromString(created.path("id").asString());
    var createdAt = Instant.parse(created.path("created_at").asString());
    var author = userId(subject);
    awaitCount(sessionId, 1);

    var row = action(sessionId, "session.created");
    assertThat(row.get("usuario_id")).isEqualTo(author);
    assertThat(row.get("entidade_id")).isEqualTo(sessionId);
    assertThat(at(row)).isEqualTo(createdAt);
    var query =
        query(
            "session_id="
                + sessionId
                + "&user_id="
                + author
                + "&action=session.created&session_title=sint%C3%A9tica"
                + "&user_name=sint%C3%A9tico&from="
                + createdAt
                + "&to="
                + createdAt);
    assertThat(query.path("total_items").asInt()).isOne();
    var entry = query.path("items").get(0);
    assertThat(entry.path("action").asString()).isEqualTo("session.created");
    assertThat(entry.path("entity").asString()).isEqualTo("session");
    assertThat(entry.path("entity_id").asString()).isEqualTo(sessionId.toString());
    assertThat(entry.path("session_title").asString()).isEqualTo(created.path("title").asString());
    assertThat(entry.path("user_id").asString()).isEqualTo(author.toString());
    assertThat(entry.path("user_name").asString()).isEqualTo("Usuário sintético");
    assertThat(entry.path("user_registration").isString()).isTrue();
    assertThat(entry.path("user_registration").asString()).isEqualTo(registration);
    assertThat(Instant.parse(entry.path("occurred_at").asString())).isEqualTo(createdAt);
    assertThat(entry.path("details").propertyNames()).isEmpty();
  }

  @Test
  void rejectedSessionRequestsLeaveNoCreationAuditOrPublication() throws Exception {
    var before = query("action=session.created").path("total_items").asInt();
    var publications = creationPublications();
    var invalid = sessionRequest(UUID.randomUUID().toString());
    assertStatus(send("POST", "/api/v1/sessions", teacher(), invalid), 422);
    var participant = token(UUID.randomUUID().toString(), "participante");
    var valid = sessionRequest(PRESET);
    assertStatus(send("POST", "/api/v1/sessions", participant, valid), 403);
    assertStatus(send("POST", "/api/v1/sessions", null, valid), 401);
    assertTotal("action=session.created", before);
    assertThat(creationPublications()).isEqualTo(publications);
  }

  @Test
  void realEnrollmentRejectionReopeningApprovalLeaveSessionEndAndReportRequestAreAudited()
      throws Exception {
    var session = createSession();
    var subject = UUID.randomUUID().toString();
    var participantToken = token(subject, "participante");
    var first = enroll(session, participantToken);
    var participation = UUID.fromString(first.path("participation_id").asString());
    var participant = userId(subject);
    var teacher = userId(TestUsers.PROFESSOR_A);
    assertStatus(
        send("POST", "/api/v1/participations/" + participation + "/reject", teacher(), null), 200);
    var rejection =
        jdbc.queryForMap("SELECT verificado_em FROM participacoes WHERE id = ?", participation);
    var second = enroll(session, participantToken);
    assertThat(second.path("participation_id")).isEqualTo(first.path("participation_id"));
    assertThat(second.path("connection_id")).isNotEqualTo(first.path("connection_id"));
    var approval =
        send("POST", "/api/v1/participations/" + participation + "/approve", teacher(), null);
    assertStatus(approval, 200);
    var approvedAt = Instant.parse(json(approval).path("verified_at").asString());
    var leave =
        send("POST", "/api/v1/participations/" + participation + "/leave", participantToken, null);
    assertStatus(leave, 200);
    var end = send("POST", "/api/v1/sessions/" + session.id() + "/end", teacher(), null);
    assertStatus(end, 200);
    var report =
        send(
            "POST",
            "/api/v1/sessions/" + session.id() + "/reports",
            teacher(),
            "{\"type\":\"general\"}");
    assertStatus(report, 202);
    awaitCount(session.id(), 8);
    var rows = rows(session.id());
    assertThat(rows)
        .extracting(row -> row.get("acao"))
        .containsExactlyInAnyOrder(
            "session.created",
            "participation.requested",
            "participation.rejected",
            "participation.requested",
            "participation.approved",
            "participation.left",
            "session.ended",
            "report.requested");
    var approved = action(session.id(), "participation.approved");
    assertThat(approved.get("usuario_id")).isEqualTo(teacher).isNotEqualTo(participant);
    assertThat(approved.get("entidade_id")).isEqualTo(participation);
    assertThat(approved.get("entidade")).isEqualTo("participation");
    assertThat(at(approved)).isEqualTo(approvedAt);
    assertThat(at(action(session.id(), "participation.rejected")))
        .isEqualTo(((Timestamp) rejection.get("verificado_em")).toInstant());
    assertThat(action(session.id(), "session.ended").get("usuario_id")).isEqualTo(teacher);
    assertThat(at(action(session.id(), "session.ended")))
        .isEqualTo(Instant.parse(json(end).path("ended_at").asString()));
    var requestedReport = action(session.id(), "report.requested");
    assertThat(requestedReport.get("entidade_id"))
        .isEqualTo(UUID.fromString(json(report).path("id").asString()));
    assertThat(requestedReport.get("usuario_id")).isEqualTo(teacher);
    var ingress =
        query("session_id=" + session.id() + "&action=participation.requested")
            .path("items")
            .get(0);
    assertThat(ingress.path("user_name").asString()).isEqualTo("Usuário sintético");
    assertThat(ingress.path("user_registration").asString()).isEqualTo(subject.substring(0, 12));
    assertThat(ingress.has("session_title")).isFalse();
    for (var row : rows) {
      assertThat(row.get("sessao_id")).isEqualTo(session.id());
      if (List.of("participation.requested", "participation.left").contains(row.get("acao"))) {
        assertThat(row.get("usuario_id")).isEqualTo(participant);
      }
      var details = json(row.get("detalhes").toString());
      assertThat(details.propertyNames())
          .allMatch(
              List.of("connection_id", "late_entry", "reopened", "closure", "type")::contains);
      assertThat(row.get("detalhes").toString())
          .doesNotContain(
              participantToken,
              "password",
              "secret",
              "windows_user",
              "access_token",
              session.code());
    }
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(pendingForSession(session.id())).isZero());
  }

  @ParameterizedTest
  @ValueSource(strings = {"general", "individual"})
  void reportListenerUsesTheOfficialContractAndDeduplicatesByReportId(String type)
      throws Exception {
    var f = fixture();
    var event =
        new br.edu.argos.reports.api.RelatorioSolicitado(
            UUID.randomUUID(),
            f.session(),
            type.equals("individual") ? f.participation() : null,
            br.edu.argos.reports.api.RelatorioSolicitado.Type.valueOf(type),
            f.author(),
            ORIGINAL);
    publish(event);
    awaitCount(f.session(), 1);
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(pendingForSession(f.session())).isZero());
    var row = action(f.session(), "report.requested");
    assertThat(row.get("id")).isEqualTo(event.reportId());
    assertThat(row.get("entidade_id")).isEqualTo(event.reportId());
    assertThat(row.get("entidade")).isEqualTo("report");
    assertThat(row.get("usuario_id")).isEqualTo(f.author());
    assertThat(at(row)).isEqualTo(ORIGINAL);
    assertThat(json(row.get("detalhes").toString()).path("type").asString()).isEqualTo(type);
    assertThat(json(row.get("detalhes").toString()).has("participation_id"))
        .isEqualTo(type.equals("individual"));
    var entry = query("session_id=" + f.session()).path("items").get(0);
    assertThat(entry.path("id").asString()).isEqualTo(event.reportId().toString());
    assertThat(entry.path("user_name").asString()).isEqualTo("Usuário sintético");
    assertThat(entry.path("user_registration").asString())
        .isEqualTo(
            jdbc.queryForObject(
                "SELECT matricula FROM usuarios WHERE id = ?", String.class, f.author()));
    assertThat(entry.path("session_title").asString()).isEqualTo("Auditoria sintética");
    assertThat(entry.path("details").path("type").asString()).isEqualTo(type);
    publish(event);
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(pendingForSession(f.session())).isZero());
    assertThat(count(f.session())).isOne();
    publish(
        new br.edu.argos.reports.api.RelatorioSolicitado(
            UUID.randomUUID(),
            f.session(),
            event.participationId(),
            event.type(),
            f.author(),
            ORIGINAL));
    awaitCount(f.session(), 2);
  }

  @Test
  void automaticEndHasNoFabricatedAuthorAndKeepsTheDeadline() throws Exception {
    var session = createSession();
    var deadline = ORIGINAL.minusSeconds(60);
    jdbc.update(
        "UPDATE sessoes_avaliacao SET horario_limite = ? WHERE id = ?",
        Timestamp.from(deadline),
        session.id());
    closeExpired.execute(Instant.now());
    awaitCount(session.id(), 2);
    var row = action(session.id(), "session.ended");
    assertThat(row.get("usuario_id")).isNull();
    assertThat(row.get("entidade_id")).isEqualTo(session.id());
    assertThat(at(row)).isEqualTo(deadline);
    assertThat(json(row.get("detalhes").toString()).path("closure").asString())
        .isEqualTo("deadline");
    var entry = query("session_id=" + session.id() + "&action=session.ended").path("items").get(0);
    assertThat(entry.has("user_name")).isFalse();
    assertThat(entry.has("user_registration")).isFalse();
    assertThat(entry.path("session_title").asString()).isEqualTo("Auditoria sintética");
    assertThat(entry.path("details").path("closure").asString()).isEqualTo("deadline");
  }

  @Test
  void isolatedListenersKeepAuthorSessionEntityAndOriginalMicroseconds() {
    var f = fixture();
    var requested =
        new IngressoSolicitado(
            f.participation(),
            f.session(),
            f.participant(),
            f.connection(),
            UUID.randomUUID(),
            false,
            true,
            true,
            ORIGINAL);
    var approved = approval(f, UUID.randomUUID(), ORIGINAL);
    var rejected =
        new ParticipanteRecusado(
            f.participation(), f.session(), f.participant(), f.connection(), f.author(), ORIGINAL);
    var left =
        new ParticipanteSaiu(
            f.participation(), f.session(), f.participant(), f.connection(), ORIGINAL);
    var ended =
        new SessaoEncerrada(
            f.session(), SessionClosure.TEACHER, ORIGINAL, f.author(), UUID.randomUUID());
    publish(requested, approved, rejected, left, ended);
    awaitCount(f.session(), 5);
    for (var row : rows(f.session())) {
      assertThat(at(row)).isEqualTo(ORIGINAL);
      assertThat(row.get("usuario_id"))
          .isEqualTo(
              List.of("participation.requested", "participation.left").contains(row.get("acao"))
                  ? f.participant()
                  : f.author());
      assertThat(row.get("entidade_id"))
          .isEqualTo(row.get("entidade").equals("session") ? f.session() : f.participation());
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT id FROM auditoria WHERE id = ?", UUID.class, approved.eventId()))
        .isEqualTo(approved.eventId());
  }

  @Test
  void producerRollbackRemovesBusinessChangeAndRegistryPublication() throws Exception {
    var session = createSession();
    awaitCount(session.id(), 1);
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(pendingForSession(session.id())).isZero());
    var jwt =
        Jwt.withTokenValue("synthetic-test-token")
            .header("alg", "RS256")
            .subject(TestUsers.PROFESSOR_A)
            .claim("matricula", TestUsers.PROFESSOR_A_REGISTRATION)
            .claim("name", "Professor A")
            .build();
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        new JwtAuthenticationToken(
            jwt,
            List.of(
                new org.springframework.security.core.authority.SimpleGrantedAuthority(
                    "ROLE_PROFESSOR"))));
    SecurityContextHolder.setContext(context);
    UUID rolledBackCreation;
    try {
      rolledBackCreation =
          new TransactionTemplate(transactions)
              .execute(
                  status -> {
                    var draft =
                        new SessionDraft(
                            "Criação revertida",
                            "TEST",
                            null,
                            Instant.now().plusSeconds(3600),
                            UUID.fromString(PRESET));
                    var createdId = createSession.execute(draft).details().session().id();
                    endSession.execute(session.id());
                    status.setRollbackOnly();
                    return createdId;
                  });
    } finally {
      SecurityContextHolder.clearContext();
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT status::text FROM sessoes_avaliacao WHERE id = ?",
                String.class,
                session.id()))
        .isEqualTo("criada");
    assertThat(rows(session.id()))
        .extracting(row -> row.get("acao"))
        .containsExactly("session.created");
    assertThat(pendingForSession(session.id())).isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM sessoes_avaliacao WHERE id = ?",
                Integer.class,
                rolledBackCreation))
        .isZero();
    assertThat(count(rolledBackCreation)).isZero();
    assertThat(pendingForSession(rolledBackCreation)).isZero();
  }

  @Test
  void transactionalPublicationRollbackNeverCreatesAnAuditEntry() {
    var f = fixture();
    var event = approval(f, UUID.randomUUID(), ORIGINAL);
    new TransactionTemplate(transactions)
        .executeWithoutResult(
            status -> {
              events.publishEvent(event);
              status.setRollbackOnly();
            });
    assertThat(count(f.session())).isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM event_publication WHERE serialized_event LIKE ?",
                Integer.class,
                "%" + event.eventId() + "%"))
        .isZero();
  }

  @Test
  void replayKeepsOneEntryButDistinctEventsAtTheSameInstantSurvive() {
    var f = fixture();
    var event = approval(f, UUID.randomUUID(), ORIGINAL);
    publish(event);
    awaitCount(f.session(), 1);
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(pendingForSession(f.session())).isZero());
    publish(event);
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(pendingForSession(f.session())).isZero());
    assertThat(count(f.session())).isOne();
    publish(approval(f, UUID.randomUUID(), ORIGINAL));
    awaitCount(f.session(), 2);
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(pendingForSession(f.session())).isZero());
    assertThat(at(actionById(event.eventId()))).isEqualTo(ORIGINAL);
  }

  @Autowired br.edu.argos.audit.persistence.AuditRepository auditStore;

  @Test
  void concurrentInsertOfTheSameIdentityIsAtomicInPostgreSQL() {
    var f = fixture();
    var record =
        br.edu.argos.audit.persistence.entities.Auditoria.forAction(
            UUID.randomUUID(),
            f.author(),
            f.session(),
            "participation.approved",
            "participation",
            f.participation(),
            Map.of(),
            ORIGINAL);
    CompletableFuture.allOf(
            CompletableFuture.runAsync(
                () ->
                    new TransactionTemplate(transactions)
                        .executeWithoutResult(status -> auditStore.append(record))),
            CompletableFuture.runAsync(
                () ->
                    new TransactionTemplate(transactions)
                        .executeWithoutResult(status -> auditStore.append(record))))
        .join();
    assertThat(count(f.session())).isOne();
  }

  @ParameterizedTest
  @ValueSource(strings = {"participation.approved", "session.created"})
  void failedListenerRemainsInRegistryAndRecoversWithItsSerializedIdentity(String action) {
    var f = fixture();
    var missingAuthor = UUID.randomUUID();
    var eventId = UUID.randomUUID();
    var event =
        action.equals("session.created")
            ? new SessaoCriada(f.session(), missingAuthor, ORIGINAL, eventId)
            : new ParticipanteAprovado(
                f.participation(),
                f.session(),
                f.participant(),
                f.connection(),
                false,
                missingAuthor,
                ORIGINAL,
                eventId);
    publish(event);
    await()
        .atMost(Duration.ofSeconds(15))
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForObject(
                            "SELECT status FROM event_publication WHERE serialized_event LIKE ?",
                            String.class,
                            "%" + eventId + "%"))
                    .isEqualTo("FAILED"));
    assertThat(count(f.session())).isZero();
    insertUser(missingAuthor);
    incomplete.resubmitIncompletePublications(
        ResubmissionOptions.defaults()
            .withMinAge(Duration.ZERO)
            .withFilter(publication -> event.equals(publication.getEvent())));
    awaitCount(f.session(), 1);
    await()
        .atMost(Duration.ofSeconds(15))
        .untilAsserted(() -> assertThat(pendingForSession(f.session())).isZero());
    var row = actionById(eventId);
    assertThat(row.get("acao")).isEqualTo(action);
    assertThat(row.get("usuario_id")).isEqualTo(missingAuthor);
    assertThat(at(row)).isEqualTo(ORIGINAL);
    publish(event);
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(pendingForSession(f.session())).isZero());
    assertThat(count(f.session())).isOne();
  }

  @ParameterizedTest
  @ValueSource(strings = {"professor", "participante", "anonymous"})
  void institutionalQueryRejectsOtherRoles(String role) throws Exception {
    var response =
        send(
            "GET",
            "/api/v1/audit",
            role.equals("anonymous") ? null : token(UUID.randomUUID().toString(), role),
            null);
    assertStatus(response, role.equals("anonymous") ? 401 : 403);
    var body = json(response);
    assertThat(body.path("status").asInt()).isEqualTo(response.statusCode());
    assertThat(body.path("instance").asString()).isEqualTo("/api/v1/audit");
    assertThat(response.headers().firstValue("content-type").orElse(""))
        .contains("application/problem+json");
  }

  @Test
  void filtersIndividuallyAndCombinedAndUnknownActionReturnsAnEmptyPage() throws Exception {
    var f = fixture();
    var other = fixture();
    publish(
        approval(f, UUID.randomUUID(), ORIGINAL),
        approval(f, UUID.randomUUID(), ORIGINAL.plusSeconds(10)),
        new ParticipanteRecusado(
            f.participation(),
            f.session(),
            f.participant(),
            f.connection(),
            f.author(),
            ORIGINAL.plusSeconds(20)),
        approval(other, UUID.randomUUID(), ORIGINAL));
    awaitCount(f.session(), 3);
    awaitCount(other.session(), 1);
    assertTotal("session_id=" + f.session(), 3);
    assertTotal("user_id=" + f.author(), 3);
    var byAction = query("action=participation.rejected");
    assertThat(byAction.path("items")).isNotEmpty();
    for (var entry : byAction.path("items")) {
      assertThat(entry.path("action").asString()).isEqualTo("participation.rejected");
    }
    var from = query("from=" + ORIGINAL.plusSeconds(10));
    for (var entry : from.path("items")) {
      assertThat(Instant.parse(entry.path("occurred_at").asString()))
          .isAfterOrEqualTo(ORIGINAL.plusSeconds(10));
    }
    var to = query("to=" + ORIGINAL);
    for (var entry : to.path("items")) {
      assertThat(Instant.parse(entry.path("occurred_at").asString())).isBeforeOrEqualTo(ORIGINAL);
    }
    assertTotal(
        "session_id="
            + f.session()
            + "&user_id="
            + f.author()
            + "&action=participation.approved&from="
            + ORIGINAL
            + "&to="
            + ORIGINAL,
        1);
    assertTotal("session_id=" + f.session() + "&action=unrecognized.action", 0);
    assertTotal("session_id=" + UUID.randomUUID(), 0);
    assertTotal("action=participation.approved%27%20OR%201%3D1--", 0);
  }

  @Test
  void titleAndAuthorFiltersMatchLiteralTextBeforeCountingAndPaging() throws Exception {
    var f = fixture();
    var other = fixture();
    jdbc.update(
        "UPDATE sessoes_avaliacao SET titulo_avaliacao = ? WHERE id = ?",
        "Auditoria %_Banco",
        f.session());
    jdbc.update(
        "UPDATE sessoes_avaliacao SET titulo_avaliacao = ? WHERE id = ?",
        "Auditoria XYBanco",
        other.session());
    jdbc.update("UPDATE usuarios SET nome_completo = ? WHERE id = ?", "Docente %_Alfa", f.author());
    jdbc.update(
        "UPDATE usuarios SET nome_completo = ? WHERE id = ?", "Docente XYAlfa", other.author());
    var oldest = UUID.randomUUID();
    var newest = UUID.randomUUID();
    publish(
        approval(f, oldest, ORIGINAL),
        approval(f, newest, ORIGINAL.plusSeconds(1)),
        new ParticipanteAprovado(
            f.participation(),
            f.session(),
            f.participant(),
            f.connection(),
            false,
            other.author(),
            ORIGINAL),
        new ParticipanteAprovado(
            other.participation(),
            other.session(),
            other.participant(),
            other.connection(),
            false,
            f.author(),
            ORIGINAL));
    awaitCount(f.session(), 3);
    awaitCount(other.session(), 1);

    var title = "session_title=%20%25_bAnCo%20";
    var name = "user_name=%25_aLfA";
    assertTotal(title, 3);
    assertTotal(name, 3);
    assertTotal(title + "&session_id=" + other.session(), 0);
    assertTotal(name + "&user_id=" + other.author(), 0);
    assertTotal("session_title=sem-correspondencia", 0);
    assertTotal("user_name=sem-correspondencia", 0);
    assertTotal("session_id=" + f.session() + "&session_title=%20&user_name=", 3);

    var combined = title + "&" + name + "&action=participation.approved&from=" + ORIGINAL;
    var first = query(combined + "&size=1");
    var second = query(combined + "&size=1&page=1");
    assertThat(first.path("total_items").asInt()).isEqualTo(2);
    assertThat(first.path("total_pages").asInt()).isEqualTo(2);
    assertThat(first.path("items").get(0).path("id").asString()).isEqualTo(newest.toString());
    assertThat(second.path("items").get(0).path("id").asString()).isEqualTo(oldest.toString());
  }

  @Test
  void paginationUsesTimeDescendingThenUuidDescendingWithNoDuplicates() throws Exception {
    var f = fixture();
    var low = UUID.fromString("00000000-0000-4000-8000-000000000001");
    var high = UUID.fromString("00000000-0000-4000-8000-000000000002");
    var newest = UUID.randomUUID();
    publish(
        approval(f, low, ORIGINAL),
        approval(f, high, ORIGINAL),
        approval(f, newest, ORIGINAL.plusSeconds(1)));
    awaitCount(f.session(), 3);
    var first = query("session_id=" + f.session() + "&size=2");
    var second = query("session_id=" + f.session() + "&size=2&page=1");
    assertThat(first.path("total_items").asLong()).isEqualTo(3);
    assertThat(first.path("total_pages").asInt()).isEqualTo(2);
    assertThat(first.path("page").asInt()).isZero();
    assertThat(first.path("size").asInt()).isEqualTo(2);
    assertThat(first.path("items").get(0).path("id").asString()).isEqualTo(newest.toString());
    assertThat(first.path("items").get(1).path("id").asString()).isEqualTo(high.toString());
    assertThat(second.path("items").get(0).path("id").asString()).isEqualTo(low.toString());
    var empty = query("session_id=" + f.session() + "&size=2&page=2");
    assertThat(empty.path("items")).isEmpty();
    assertThat(empty.path("total_items").asInt()).isEqualTo(3);
    var defaults = query("session_id=" + f.session());
    assertThat(defaults.path("page").asInt()).isZero();
    assertThat(defaults.path("size").asInt()).isEqualTo(50);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "session_id=invalid",
        "user_id=invalid",
        "from=invalid",
        "to=invalid",
        "page=-1",
        "page=wrong",
        "size=0",
        "size=201",
        "action=",
        "action=%20",
        "action=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        "from=2026-12-06T00:00:00Z&to=2026-12-05T00:00:00Z",
        "page=2147483647&size=200"
      })
  void invalidParametersUseTheExistingProblemDetailContract(String parameters) throws Exception {
    var response = send("GET", "/api/v1/audit?" + parameters, coordinator(), null);
    assertStatus(response, 400);
    assertThat(json(response).path("type").asString())
        .isEqualTo("urn:argos:problem:validation-error");
    assertThat(json(response).path("errors")).isNotEmpty();
  }

  @Test
  void nfr10AuditScopeRejectsMutationsAndPreservesTheOriginalAuthorizedQuery() throws Exception {
    var session = createSession();
    var enrolled = enroll(session, token(UUID.randomUUID().toString(), "participante"));
    assertStatus(
        send(
            "POST",
            "/api/v1/participations/" + enrolled.path("participation_id").asString() + "/approve",
            teacher(),
            null),
        200);
    awaitCount(session.id(), 3);
    var path = "/api/v1/audit?session_id=" + session.id();
    var beforeResponse = send("GET", path, coordinator(), null);
    assertStatus(beforeResponse, 200);
    var before = json(beforeResponse);
    var id = before.path("items").get(0).path("id").asString();
    for (var role : List.of("professor", "coordenador", "participante")) {
      var caller = token(UUID.randomUUID().toString(), role);
      for (var method : List.of("POST", "PUT", "PATCH", "DELETE")) {
        assertStatus(send(method, "/api/v1/audit/" + id, caller, "{\"action\":\"tampered\"}"), 403);
        assertStatus(send(method, "/api/v1/audit", caller, "{\"action\":\"tampered\"}"), 403);
      }
    }
    var afterResponse = send("GET", path, coordinator(), null);
    assertStatus(afterResponse, 200);
    assertThat(json(afterResponse)).isEqualTo(before);
    assertThat(count(session.id())).isEqualTo(3);
    var evidence = Path.of("target", "audit-evidence");
    Files.createDirectories(evidence);
    Files.writeString(evidence.resolve("nfr10-before.json"), beforeResponse.body());
    Files.writeString(evidence.resolve("nfr10-after.json"), afterResponse.body());
  }

  private Fixture fixture() {
    var author = UUID.randomUUID();
    var participant = UUID.randomUUID();
    var session = UUID.randomUUID();
    insertUser(author);
    insertUser(participant);
    jdbc.update(
        """
        INSERT INTO sessoes_avaliacao (id, professor_id, preset_id, titulo_avaliacao, turma, status,
          horario_limite, codigo_acesso_hash, codigo_acesso_gerado_em, blacklist_versao_atual, criado_em)
        VALUES (?, ?, ?::uuid, 'Auditoria sintética', 'TEST', 'criada', ?, ?, ?, 1, ?)
        """,
        session,
        author,
        PRESET,
        Timestamp.from(Instant.now().plusSeconds(3600)),
        UUID.randomUUID().toString(),
        Timestamp.from(ORIGINAL),
        Timestamp.from(ORIGINAL));
    var participation = UUID.randomUUID();
    var computer = UUID.randomUUID();
    var connection = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO participacoes (id, sessao_id, participante_id, status_participacao, aviso_aceito_em, ingresso_tardio, criado_em) VALUES (?, ?, ?, 'confirmado', ?, false, ?)",
        participation,
        session,
        participant,
        Timestamp.from(ORIGINAL),
        Timestamp.from(ORIGINAL));
    jdbc.update(
        "INSERT INTO computadores (id, identificador_hash, nome_host, criado_em) VALUES (?, ?, 'LAB-TEST', ?)",
        computer,
        UUID.randomUUID().toString(),
        Timestamp.from(ORIGINAL));
    jdbc.update(
        "INSERT INTO conexoes (id, participacao_id, computador_id, sistema_operacional, conta_so, conta_so_divergente, status_conexao, ingressado_em, ultimo_numero_sequencia) VALUES (?, ?, ?, 'Windows', 'synthetic', false, 'online', ?, 0)",
        connection,
        participation,
        computer,
        Timestamp.from(ORIGINAL));
    return new Fixture(author, participant, session, participation, connection);
  }

  private void insertUser(UUID id) {
    jdbc.update(
        "INSERT INTO usuarios (id, identity_subject, matricula, nome_completo, criado_em) VALUES (?, ?, ?, 'Usuário sintético', ?)",
        id,
        id.toString(),
        String.valueOf(REGISTRATIONS.incrementAndGet()),
        Timestamp.from(ORIGINAL));
  }

  private ParticipanteAprovado approval(Fixture f, UUID id, Instant at) {
    return new ParticipanteAprovado(
        f.participation(), f.session(), f.participant(), f.connection(), false, f.author(), at, id);
  }

  private void publish(Object... published) {
    new TransactionTemplate(transactions)
        .executeWithoutResult(
            status -> {
              for (var event : published) {
                events.publishEvent(event);
              }
            });
  }

  private int pendingForSession(UUID id) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM event_publication WHERE completion_date IS NULL AND serialized_event LIKE ?",
        Integer.class,
        "%" + id + "%");
  }

  private int creationPublications() {
    return jdbc.queryForObject(
        "SELECT count(*) FROM event_publication WHERE event_type = ?",
        Integer.class,
        SessaoCriada.class.getName());
  }

  private int count(UUID session) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM auditoria WHERE sessao_id = ?", Integer.class, session);
  }

  private void awaitCount(UUID session, int expected) {
    await()
        .atMost(Duration.ofSeconds(15))
        .untilAsserted(() -> assertThat(count(session)).isEqualTo(expected));
  }

  private List<Map<String, Object>> rows(UUID session) {
    return jdbc.queryForList(
        "SELECT * FROM auditoria WHERE sessao_id = ? ORDER BY ocorrido_em, id", session);
  }

  private Map<String, Object> action(UUID session, String action) {
    return jdbc.queryForMap(
        "SELECT * FROM auditoria WHERE sessao_id = ? AND acao = ?", session, action);
  }

  private Map<String, Object> actionById(UUID id) {
    return jdbc.queryForMap("SELECT * FROM auditoria WHERE id = ?", id);
  }

  private static Instant at(Map<String, Object> row) {
    return ((Timestamp) row.get("ocorrido_em")).toInstant();
  }

  private UUID userId(String subject) {
    return jdbc.queryForObject(
        "SELECT id FROM usuarios WHERE identity_subject = ?", UUID.class, subject);
  }

  private Session createSession() throws Exception {
    var response = send("POST", "/api/v1/sessions", teacher(), sessionRequest(PRESET));
    assertStatus(response, 201);
    return new Session(
        UUID.fromString(json(response).path("id").asString()),
        json(response).path("code").asString());
  }

  private static String sessionRequest(String preset) {
    return """
        {"title":"Auditoria sintética","class_group":"TEST","deadline":"%s","preset_id":"%s"}
        """
        .formatted(Instant.now().plusSeconds(3600).truncatedTo(ChronoUnit.SECONDS), preset);
  }

  private JsonNode enroll(Session session, String token) throws Exception {
    var hash = (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
    var response =
        send(
            "POST",
            "/api/v1/enrollments",
            token,
            """
        {"code":"%s","notice_accepted_at":"%s","computer_id_hash":"%s","hostname":"LAB-TEST",
         "windows_user":"synthetic","os":"Windows 11","initial_state":{"programs":[],
         "browser_extensions":[],"vscode_extensions":[],"monitors":[],"network":{"interfaces":[]},"proxy":{"enabled":false}}}
        """
                .formatted(session.code(), Instant.now().truncatedTo(ChronoUnit.SECONDS), hash));
    assertStatus(response, 201);
    return json(response);
  }

  private static String token(String subject, String role) {
    return FakeIssuer.shared()
        .accessToken(
            claims ->
                claims
                    .subject(subject)
                    .claim(
                        "matricula",
                        switch (subject) {
                          case TestUsers.PROFESSOR_A -> TestUsers.PROFESSOR_A_REGISTRATION;
                          case TestUsers.COORDINATOR -> COORDINATOR_REGISTRATION;
                          default -> subject.substring(0, 12);
                        })
                    .claim("name", "Usuário sintético")
                    .claim(
                        "realm_access", Map.of("roles", List.of(role, FakeIssuer.DEFAULT_ROLES))));
  }

  private static String teacher() {
    return token(TestUsers.PROFESSOR_A, "professor");
  }

  private static String coordinator() {
    return token(TestUsers.COORDINATOR, "coordenador");
  }

  private HttpResponse<String> send(String method, String path, String token, String body)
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

  private JsonNode query(String parameters) throws Exception {
    var response = send("GET", "/api/v1/audit?" + parameters, coordinator(), null);
    assertStatus(response, 200);
    return json(response);
  }

  private void assertTotal(String parameters, int expected) throws Exception {
    assertThat(query(parameters).path("total_items").asInt()).isEqualTo(expected);
  }

  private static JsonNode json(HttpResponse<String> response) {
    return json(response.body());
  }

  private static JsonNode json(String body) {
    return ApiHttpTest.json(body);
  }

  private static void assertStatus(HttpResponse<String> response, int expected) {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(expected);
  }
}
