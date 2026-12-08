package br.edu.argos.evidence.messaging;

import static br.edu.argos.support.MonitoringApi.professorA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import br.edu.argos.evidence.ports.EvidenceFiles.Unconfirmed;
import br.edu.argos.evidence.ports.EvidenceStore.PendingCheck;
import br.edu.argos.evidence.usecases.ReconcileEvidence;
import br.edu.argos.sessions.api.SessionMonitoring;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.ExampleEvidence;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.MonitoringApi;
import br.edu.argos.support.MonitoringApi.Enrolled;
import br.edu.argos.support.MonitoringApi.Session;
import br.edu.argos.support.SimulatedClient;
import br.edu.argos.support.SseStream;
import br.edu.argos.support.TestBroker;
import br.edu.argos.support.TestStorage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class EvidenceIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  @Container static final TestBroker BROKER = new TestBroker();
  @Container static final TestStorage STORAGE = new TestStorage("argos-evidence");
  private static final String DLQ = EvidenceReceiptListener.QUEUE + ".dlq";
  private static final byte[] JPEG = ExampleEvidence.jpeg();
  private static final String SHA = ExampleEvidence.sha256(JPEG);

  @LocalServerPort private int port;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private ReconcileEvidence reconcile;
  @Autowired private EvidenceRecovery recovery;
  @Autowired private SessionMonitoring sessions;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private ApplicationContext beans;

  @MockitoBean(name = "scheduledJobsClock")
  private Clock jobsClock;

  @MockitoSpyBean private EvidenceReceiptListener listener;
  private MonitoringApi api;

  @DynamicPropertySource
  static void configure(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    registry.add("argos.sessions.deadline-check-interval", () -> "PT1H");
    registry.add("argos.participation.presence-initial-delay", () -> "PT1H");
    registry.add("argos.evidence.pending-check.interval", () -> "PT1H");
    registry.add("argos.retention.enabled", () -> "false");
    registry.add("argos.resilience.wait-duration-in-open-state", () -> "PT1S");
    registry.add("argos.resilience.minimum-number-of-calls", () -> "2");
    registry.add("argos.resilience.connect-timeout", () -> "PT2S");
    registry.add("argos.resilience.read-timeout", () -> "PT3S");
    registry.add("spring.modulith.events.staleness.check-interval", () -> "PT1S");
    registry.add("spring.modulith.events.staleness.processing", () -> "PT2S");
    BROKER.register(registry);
    STORAGE.registerEvidence(registry);
  }

  @BeforeEach
  void setUp() {
    api = new MonitoringApi(port);
    when(jobsClock.instant()).thenAnswer(ignored -> Instant.now());
  }

  @Test
  @DisplayName("T29 EVD-015 — ausência só após o fim efetivo mais dez minutos")
  void marksOnlyDueEvidenceWithProvenAbsence() throws Exception {
    var closed = openSession();
    var active = openSession();
    var absent = UUID.randomUUID();
    var stillActive = UUID.randomUUID();
    event(closed, 1, absent, SHA);
    event(active, 1, stillActive, SHA);
    awaitState(absent, "pendente");
    awaitState(stillActive, "pendente");
    api.end(closed.session());
    var due = endedAt(closed).plus(Duration.ofMinutes(10));
    runPendingChecks(due.minusNanos(1_000));
    awaitState(absent, "pendente");
    when(jobsClock.instant()).thenReturn(due);
    var factory = beans.getAutowireCapableBeanFactory();
    var restarted = factory.createBean(beans.getBean("pendingEvidenceCheck").getClass());
    try {
      ReflectionTestUtils.invokeMethod(restarted, "check");
    } finally {
      factory.destroyBean(restarted);
    }
    awaitState(absent, "nao_recebida");
    runPendingChecks(due.plusSeconds(60));
    awaitState(absent, "nao_recebida");
    awaitState(stillActive, "pendente");
    assertThat(
            api.send(
                    "GET",
                    "/api/v1/sessions/" + closed.session().id() + "/events",
                    professorA(),
                    null)
                .body())
        .contains(absent.toString(), "\"status\":\"not_received\"");
  }

  @Test
  @DisplayName("T29 NFR-23 — recupera JPEG versionado, alerta divergência e preserva resultado")
  void reconcilesLostNoticeAndDivergentHashFromRealMultipart() throws Exception {
    var fixture = openSession();
    var found = UUID.randomUUID();
    var divergent = UUID.randomUUID();
    event(fixture, 1, found, SHA);
    event(fixture, 2, divergent, "a".repeat(64));
    awaitState(found, "pendente");
    awaitState(divergent, "pendente");
    var stored = STORAGE.putMultipart(key(fixture, found), JPEG, () -> {});
    STORAGE.putMultipart(key(fixture, divergent), JPEG, () -> {});
    await().until(() -> Instant.now().isAfter(stored.lastModified().plusSeconds(2)));
    api.end(fixture.session());
    var due = endedAt(fixture).plus(Duration.ofMinutes(10));
    runPendingChecks(due);
    awaitState(found, "recebida");
    awaitState(divergent, "inconsistente");
    runPendingChecks(due.plusSeconds(60));
    assertThat(download(found, professorA()).body()).containsExactly(JPEG);
    assertThat(download(divergent, professorA()).statusCode()).isEqualTo(409);
    assertThat(
            jdbc.queryForObject(
                """
        SELECT count(*) FROM eventos
         WHERE tipo_evento = 'evidence_inconsistent' AND dados_evento->>'evidence_id' = ?
        """,
                Integer.class,
                divergent.toString()))
        .isOne();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM avisos_evidencias WHERE evidencia_id = ?",
                Integer.class,
                found))
        .isZero();
  }

  @Test
  @DisplayName("T29 TRN-18 — prova da conclusão multipart e aviso genuíno após a conferência")
  void repairsAnAbsenceOnlyAfterTheGenuineReceipt() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    api.end(fixture.session());
    var end = endedAt(fixture);
    var due = end.plus(Duration.ofMinutes(10));
    runPendingChecks(due);
    awaitState(id, "nao_recebida");
    var stored =
        STORAGE.putMultipart(
            key(fixture, id),
            JPEG,
            () -> {
              var target = Instant.now().plusSeconds(2);
              await().until(() -> !Instant.now().isBefore(target));
            });
    assertThat(stored.versionId()).isNotBlank();
    assertThat(stored.lastModified()).isAfter(stored.partStoredAt());
    assertThat(stored.lastModified().plusSeconds(1)).isAfter(stored.requestedAt());
    assertThat(stored.lastModified()).isBeforeOrEqualTo(stored.confirmedAt());
    runPendingChecks(due.plusSeconds(60));
    awaitState(id, "nao_recebida");
    publish(id, receipt(fixture, id, SHA, stored.partStoredAt(), true));
    await()
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForObject(
                            "SELECT count(*) FROM avisos_evidencias WHERE evidencia_id = ?",
                            Integer.class,
                            id))
                    .isOne());
    runPendingChecks(due.plusSeconds(90));
    awaitState(id, "recebida_com_atraso");
    assertThat(
            jdbc.queryForObject(
                    "SELECT recebida_em FROM evidencias WHERE id = ?", Timestamp.class, id)
                .toInstant())
        .isEqualTo(stored.lastModified());
  }

  @Test
  @DisplayName("T29 NFR-23 — negação e indisponibilidade do MinIO preservam pendência")
  void leavesPendingUntilStorageActuallyConfirmsAbsence() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    api.end(fixture.session());
    var due = endedAt(fixture).plus(Duration.ofMinutes(10));
    STORAGE.setEvidenceReaderEnabled(false);
    try {
      runPendingChecks(due);
      awaitState(id, "pendente");
    } finally {
      STORAGE.setEvidenceReaderEnabled(true);
    }
    STORAGE.pause();
    try {
      runPendingChecks(due.plusSeconds(61));
      awaitState(id, "pendente");
    } finally {
      STORAGE.unpause();
    }
    var retryTime = new java.util.concurrent.atomic.AtomicLong(122);
    await()
        .atMost(Duration.ofSeconds(15))
        .pollInterval(Duration.ofSeconds(2))
        .until(
            () -> {
              runPendingChecks(due.plusSeconds(retryTime.getAndAdd(61)));
              return "nao_recebida"
                  .equals(
                      jdbc.queryForObject(
                          "SELECT status_evidencia::text FROM evidencias WHERE id = ?",
                          String.class,
                          id));
            });
  }

  @Test
  void rejectsAnObjectStoredAfterTheWindowDespiteAnEarlierJournalTime() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    var print = event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    var heartbeat = MonitoringApi.json(api.heartbeat(fixture.enrolled(), 1, true));
    var expiry =
        com.nimbusds.jwt.SignedJWT.parse(heartbeat.path("proof_token").asString())
            .getJWTClaimsSet()
            .getExpirationTime()
            .toInstant();
    api.end(fixture.session());
    var end = moveFixtureEnd(fixture, print, Instant.now().minus(Duration.ofMinutes(11)));
    assertThat(expiry).isAfter(Instant.now());
    runPendingChecks(Instant.now());
    awaitState(id, "nao_recebida");
    STORAGE.putMultipart(key(fixture, id), JPEG, () -> {});
    publish(id, receipt(fixture, id, SHA, end.plus(Duration.ofMinutes(9)), true));
    await()
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForObject(
                            "SELECT count(*) FROM avisos_evidencias WHERE evidencia_id = ?",
                            Integer.class,
                            id))
                    .isOne());
    runPendingChecks(Instant.now().plusSeconds(60));
    awaitState(id, "nao_recebida");
    assertThat(
            jdbc.queryForObject(
                "SELECT rejeicao FROM avisos_evidencias WHERE evidencia_id = ?", String.class, id))
        .isEqualTo("fora_da_janela");
  }

  @Test
  void discardsAnAbsenceObservedBeforeTheReceiptCommitted() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    api.end(fixture.session());
    var end = endedAt(fixture);
    var stale = new PendingCheck(id, key(fixture, id), end);
    var inspection =
        beans.getBean(br.edu.argos.evidence.ports.EvidenceFiles.class).inspect(stale.storageKey());
    assertThat(inspection).isEqualTo(Unconfirmed.ABSENT);
    await().until(() -> Instant.now().isAfter(end.plusSeconds(2)));
    var object = STORAGE.putMultipart(stale.storageKey(), JPEG, () -> {});
    publishAndAwaitReceipt(fixture, id, object.partStoredAt());
    runPendingChecks(Instant.now());
    awaitState(id, "recebida_com_atraso");
    assertThat(reconcile.onInspection(stale, inspection, end.plus(Duration.ofMinutes(10))))
        .isEqualTo(ReconcileEvidence.CheckResult.OBSOLETE);
    awaitState(id, "recebida_com_atraso");
  }

  private Instant endedAt(Fixture fixture) {
    return jdbc.queryForObject(
            "SELECT finalizado_em FROM sessoes_avaliacao WHERE id = ?",
            Timestamp.class,
            UUID.fromString(fixture.session().id()))
        .toInstant();
  }

  private void runPendingChecks(Instant now) {
    when(jobsClock.instant()).thenReturn(now);
    ReflectionTestUtils.invokeMethod(beans.getBean("pendingEvidenceCheck"), "check");
  }

  @Test
  @DisplayName(
      "CT-058, CT-061, EVD-003/004/008/009, NFR-13/15/17 — vínculo, hash e leitura autorizada")
  void storesThenDownloadsForOwnerAndCoordinator() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    var print = event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    assertThat(download(id, professorA()).statusCode()).isEqualTo(409);
    var notice = receipt(fixture, id, SHA, Instant.now(), false);
    STORAGE.put(key(fixture, id), JPEG);
    publish(id, notice);
    publish(id, notice);
    assertThat(api.events(fixture.enrolled(), SimulatedClient.batch(print)).statusCode())
        .isEqualTo(202);
    awaitState(id, "recebida");

    assertThat(
            jdbc.queryForMap(
                """
        SELECT e.evento_id, c.id AS connection_id, c.computador_id, p.id AS participation_id, p.sessao_id,
               p.participante_id, e.sha256, e.tamanho_bytes
          FROM evidencias e
          JOIN eventos v ON v.id = e.evento_id
          JOIN conexoes c ON c.id = v.conexao_id
          JOIN participacoes p ON p.id = c.participacao_id WHERE e.id = ?
        """,
                id))
        .containsEntry("evento_id", UUID.fromString(print.get("id").toString()))
        .containsEntry("connection_id", UUID.fromString(fixture.enrolled().connectionId()))
        .containsEntry("participation_id", UUID.fromString(fixture.enrolled().participationId()))
        .containsEntry("sessao_id", UUID.fromString(fixture.session().id()))
        .containsEntry("sha256", SHA)
        .containsEntry("tamanho_bytes", JPEG.length)
        .containsKeys("computador_id", "participante_id");

    for (var token : List.of(professorA(), coordinator())) {
      var response = download(id, token);
      assertThat(response.statusCode()).isEqualTo(200);
      assertThat(response.headers().firstValue("Content-Type")).hasValue("image/jpeg");
      assertThat(response.headers().firstValue("Cache-Control")).hasValue("no-store");
      assertThat(response.body()).containsExactly(JPEG);
    }
    assertThat(download(id, professorB()).statusCode()).isEqualTo(403);
    assertThat(download(id, fixture.enrolled().participant().token()).statusCode()).isEqualTo(403);
    assertThat(download(id, null).statusCode()).isEqualTo(401);
    assertThat(download(UUID.randomUUID(), professorA()).statusCode()).isEqualTo(404);
    var views =
        api.send(
            "GET", "/api/v1/sessions/" + fixture.session().id() + "/events", professorA(), null);
    assertThat(views.body()).contains(id.toString(), "\"status\":\"received\"");
  }

  @Test
  @DisplayName("EVD-014 e EVD-022 — aviso antes do evento, concorrência e conteúdo idêntico")
  void reconcilesEarlyAndConcurrentReceiptsWithoutHashUniqueness() throws Exception {
    var fixture = openSession();
    var early = UUID.randomUUID();
    var parallel = UUID.randomUUID();
    STORAGE.put(key(fixture, early), JPEG);
    STORAGE.put(key(fixture, parallel), JPEG);
    var notice = receipt(fixture, early, SHA, Instant.now(), false);
    publish(early, notice);
    await()
        .untilAsserted(
            () ->
                assertThat(
                        count(
                            "SELECT COUNT(*) FROM avisos_evidencias WHERE evidencia_id = ?", early))
                    .isOne());
    assertThat(count("SELECT COUNT(*) FROM evidencias WHERE id = ?", early)).isZero();

    var at = Instant.now();
    var first = fixture.client().signed(1, draft(early, SHA).at(at));
    var second = fixture.client().signed(2, draft(parallel, SHA).at(at));
    publish(parallel, receipt(fixture, parallel, SHA, Instant.now(), false));
    assertThat(api.events(fixture.enrolled(), SimulatedClient.batch(first, second)).statusCode())
        .isEqualTo(202);
    publish(early, notice);
    awaitState(early, "recebida");
    awaitState(parallel, "recebida");
    assertThat(
            jdbc.queryForList(
                "SELECT DISTINCT sha256 FROM evidencias WHERE id IN (?, ?)",
                String.class,
                early,
                parallel))
        .containsExactly(SHA);
    assertThat(download(early, professorA()).body()).containsExactly(JPEG);
    assertThat(download(parallel, professorA()).body()).containsExactly(JPEG);

    assertThatThrownBy(
            () ->
                jdbc.update(
                    """
        INSERT INTO evidencias (id, evento_id, sha256, storage_key, status_evidencia, criado_em)
        SELECT ?, evento_id, sha256, storage_key, status_evidencia, now() FROM evidencias WHERE id = ?
        """,
                    UUID.randomUUID(),
                    early))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    """
        INSERT INTO evidencias (id, evento_id, sha256, storage_key, status_evidencia, criado_em)
        SELECT ?, ?, sha256, storage_key, status_evidencia, now() FROM evidencias WHERE id = ?
        """,
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    early))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    """
        INSERT INTO evidencias (id, evento_id, sha256, storage_key, status_evidencia, criado_em)
        SELECT ?, NULL, sha256, storage_key, status_evidencia, now() FROM evidencias WHERE id = ?
        """,
                    UUID.randomUUID(),
                    early))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("EVD-020 e NFR-22B — alerta de integridade no SSE e na persistência, uma vez")
  void reportsHashMismatchWithTheExistingSseContract() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    event(fixture, 1, id, "0".repeat(64));
    awaitState(id, "pendente");
    try (var stream = openStream(fixture)) {
      var notice = receipt(fixture, id, SHA, Instant.now(), false);
      STORAGE.put(key(fixture, id), JPEG);
      publish(id, notice);
      publish(id, notice);
      awaitState(id, "inconsistente");
      assertThat(download(id, professorA()).statusCode()).isEqualTo(409);
      assertThat(
              stream.await(
                  "alerta",
                  data -> data.toString().contains("evidence_inconsistent"),
                  Duration.ofSeconds(10)))
          .isNotNull();
      assertThat(alertCount("evidence_inconsistent", id)).isOne();
    }
  }

  @Test
  void persistsAnOrphanAlertOnlyWithVerifiedOriginAndKeepsItAfterReconciliation() throws Exception {
    var fixture = openSession();
    var verified = UUID.randomUUID();
    var legacy = UUID.randomUUID();
    publish(verified, receipt(fixture, verified, SHA, Instant.now(), true));
    publish(legacy, receipt(fixture, legacy, SHA, Instant.now(), false));
    await()
        .untilAsserted(
            () ->
                assertThat(
                        count(
                            "SELECT COUNT(*) FROM avisos_evidencias WHERE evidencia_id IN (?, ?)",
                            verified,
                            legacy))
                    .isEqualTo(2));
    reconcile.checkMissingEvent(verified);
    assertThat(alertCount("evidence_event_missing", verified)).isZero();
    jdbc.update(
        "UPDATE avisos_evidencias SET primeiro_aviso_em = now() - interval '10 minutes' WHERE evidencia_id IN (?, ?)",
        verified,
        legacy);
    CompletableFuture.allOf(
            CompletableFuture.runAsync(() -> reconcile.checkMissingEvent(verified)),
            CompletableFuture.runAsync(() -> reconcile.checkMissingEvent(verified)))
        .get(10, TimeUnit.SECONDS);
    reconcile.checkMissingEvent(legacy);
    assertThat(alertCount("evidence_event_missing", verified)).isOne();
    assertThat(alertCount("evidence_event_missing", legacy)).isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT origem_pendente FROM avisos_evidencias WHERE evidencia_id = ?",
                Boolean.class,
                legacy))
        .isTrue();

    event(fixture, 1, verified, SHA);
    event(fixture, 2, legacy, SHA);
    awaitState(verified, "recebida");
    awaitState(legacy, "recebida");
    assertThat(alertCount("evidence_event_missing", verified)).isOne();
  }

  @Test
  void enrichesALegacyOrphanWithoutResettingTheDeadlineOrReplacingVerifiedOrigin()
      throws Exception {
    var fixture = openSession();
    var other = api.enrollAndApprove(fixture.session());
    var id = UUID.randomUUID();
    var receivedAt = Instant.now();
    var legacy = receipt(fixture, id, SHA, receivedAt, false);
    var enriched = receipt(fixture, id, SHA, receivedAt, true);
    publish(id, legacy);
    await()
        .untilAsserted(
            () ->
                assertThat(
                        count("SELECT COUNT(*) FROM avisos_evidencias WHERE evidencia_id = ?", id))
                    .isOne());
    jdbc.update(
        "UPDATE avisos_evidencias SET primeiro_aviso_em = now() - interval '10 minutes' WHERE evidencia_id = ?",
        id);
    var first = firstNotice(id);
    reconcile.checkMissingEvent(id);
    assertThat(alertCount("evidence_event_missing", id)).isZero();

    publish(id, enriched.replace(fixture.enrolled().connectionId(), other.connectionId()));
    assertThat(awaitDlq(id, Duration.ofSeconds(15))).isNotNull();
    assertThat(origin(id)).isNull();

    publish(id, enriched);
    await()
        .untilAsserted(
            () ->
                assertThat(origin(id))
                    .isEqualTo(UUID.fromString(fixture.enrolled().connectionId())));
    publish(id, legacy);
    publish(id, enriched);
    assertThat(firstNotice(id)).isEqualTo(first);
    reconcile.checkMissingEvent(id);
    assertThat(alertCount("evidence_event_missing", id)).isOne();

    publish(id, enriched.replace(fixture.enrolled().connectionId(), other.connectionId()));
    assertThat(awaitDlq(id, Duration.ofSeconds(15))).isNotNull();
    assertThat(origin(id)).isEqualTo(UUID.fromString(fixture.enrolled().connectionId()));
    assertThat(firstNotice(id)).isEqualTo(first);
  }

  @Test
  void verifiesEnrichmentAgainstTheOriginalEventEvenIfTheReceiptWasAlreadyReconciled()
      throws Exception {
    var fixture = openSession();
    var anotherSession = openSession();
    var id = UUID.randomUUID();
    var receivedAt = Instant.now();
    event(fixture, 1, id, SHA);
    publish(id, receipt(fixture, id, SHA, receivedAt, false));
    awaitState(id, "recebida");
    var first = firstNotice(id);
    var enriched = receipt(fixture, id, SHA, receivedAt, true);

    publish(
        id,
        enriched.replace(
            fixture.enrolled().connectionId(), anotherSession.enrolled().connectionId()));
    assertThat(awaitDlq(id, Duration.ofSeconds(5))).isNotNull();
    assertThat(origin(id)).isNull();
    publish(id, enriched.replace(fixture.session().id(), anotherSession.session().id()));
    assertThat(awaitDlq(id, Duration.ofSeconds(5))).isNotNull();

    publish(id, enriched);
    await()
        .untilAsserted(
            () ->
                assertThat(origin(id))
                    .isEqualTo(UUID.fromString(fixture.enrolled().connectionId())));
    assertThat(firstNotice(id)).isEqualTo(first);
    assertThat(alertCount("evidence_event_missing", id)).isZero();
    awaitState(id, "recebida");
  }

  private Timestamp firstNotice(UUID id) {
    return jdbc.queryForObject(
        "SELECT primeiro_aviso_em FROM avisos_evidencias WHERE evidencia_id = ?",
        Timestamp.class,
        id);
  }

  private UUID origin(UUID id) {
    return jdbc.queryForObject(
        "SELECT conexao_id FROM avisos_evidencias WHERE evidencia_id = ?", UUID.class, id);
  }

  @Test
  void recoversAnInterruptedModulithPublicationFromPostgres() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    await()
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForObject(
                            """
                        SELECT COUNT(*) FROM event_publication
                         WHERE listener_id = ? AND strpos(serialized_event, ?) > 0
                           AND completion_date IS NOT NULL
                        """,
                            Long.class,
                            PrintListener.ID,
                            id.toString()))
                    .isOne());

    jdbc.update(
        """
        INSERT INTO avisos_evidencias
            (evidencia_id, storage_key, sha256, tamanho_bytes, recebida_em)
        VALUES (?, ?, ?, ?, now())
        """,
        id,
        key(fixture, id),
        SHA,
        JPEG.length);
    jdbc.update(
        """
        UPDATE event_publication
           SET status = 'PROCESSING', completion_date = NULL,
               publication_date = now() - interval '1 minute'
         WHERE listener_id = ? AND strpos(serialized_event, ?) > 0
        """,
        PrintListener.ID,
        id.toString());

    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForObject(
                            "SELECT status FROM event_publication WHERE listener_id = ? AND strpos(serialized_event, ?) > 0",
                            String.class,
                            PrintListener.ID,
                            id.toString()))
                    .isEqualTo("FAILED"));
    recovery.resubmit();
    awaitState(id, "recebida");
  }

  @Test
  void classifiesTheCompletedMultipartWhenItCrossesTheEffectiveEnd() throws Exception {
    var fixture = openSession();
    var normal = UUID.randomUUID();
    var late = UUID.randomUUID();
    event(fixture, 1, normal, SHA);
    event(fixture, 2, late, SHA);
    awaitState(normal, "pendente");
    awaitState(late, "pendente");
    var before = STORAGE.putMultipart(key(fixture, normal), JPEG, () -> {});
    await().until(() -> Instant.now().isAfter(before.lastModified().plusSeconds(2)));
    var after =
        STORAGE.putMultipart(
            key(fixture, late),
            JPEG,
            () -> {
              // As duas partes já existem. A sessão termina antes de confirmar a segunda versão.
              await().untilAsserted(() -> api.end(fixture.session()));
              var waitUntil = Instant.now().plusSeconds(2);
              await().until(() -> Instant.now().isAfter(waitUntil));
            });
    var end = endedAt(fixture);
    assertThat(after.partStoredAt()).isBefore(end);
    assertThat(after.lastModified()).isAfter(end);
    publishAndAwaitReceipt(fixture, normal, before.partStoredAt());
    publishAndAwaitReceipt(fixture, late, after.partStoredAt());
    awaitState(late, "pendente");
    assertThat(Instant.now()).isBefore(end.plus(Duration.ofMinutes(10)));
    runPendingChecks(Instant.now());
    awaitState(normal, "recebida");
    awaitState(late, "recebida_com_atraso");
    assertThat(firstNotice(late)).isNotNull();
    assertThat(
            jdbc.queryForObject(
                    "SELECT recebida_em FROM evidencias WHERE id = ?", Timestamp.class, late)
                .toInstant())
        .isEqualTo(after.lastModified());
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 10})
  void keepsTheReceiptPendingWhenTheObjectSecondCrossesABoundary(int minutes) throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    var print = event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    api.end(fixture.session());
    var stored = STORAGE.putMultipart(key(fixture, id), JPEG, () -> {});
    var end =
        moveFixtureEnd(
            fixture,
            print,
            stored.lastModified().minus(Duration.ofMinutes(minutes)).plusMillis(500));
    publishAndAwaitReceipt(fixture, id, end.minusSeconds(1));
    runPendingChecks(end.plus(Duration.ofMinutes(10)).plusSeconds(2));
    awaitState(id, "pendente");
    assertThat(
            jdbc.queryForMap(
                "SELECT reconciliado_em, rejeicao FROM avisos_evidencias WHERE evidencia_id = ?",
                id))
        .containsEntry("reconciliado_em", null)
        .containsEntry("rejeicao", null);
  }

  @Test
  void rejectsAMultipartStartedInsideTheWindowButCompletedAfterIt() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    var print = event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    api.end(fixture.session());
    var journalTime = Instant.now();
    var stored =
        STORAGE.putMultipart(
            key(fixture, id),
            JPEG,
            () -> {
              var waitUntil = Instant.now().plusSeconds(3);
              await().until(() -> Instant.now().isAfter(waitUntil));
            });
    var end =
        moveFixtureEnd(
            fixture, print, stored.requestedAt().minusSeconds(2).minus(Duration.ofMinutes(10)));
    var cutoff = end.plus(Duration.ofMinutes(10));
    assertThat(journalTime).isAfter(end).isBefore(cutoff);
    assertThat(stored.partStoredAt()).isBefore(cutoff);
    assertThat(stored.lastModified()).isAfter(cutoff);
    publishAndAwaitReceipt(fixture, id, journalTime);
    runPendingChecks(Instant.now());
    assertThat(
            jdbc.queryForObject(
                "SELECT rejeicao FROM avisos_evidencias WHERE evidencia_id = ?", String.class, id))
        .isEqualTo("fora_da_janela");
    awaitState(id, "pendente");
    assertThat(download(id, professorA()).statusCode()).isEqualTo(409);
  }

  @Test
  void keepsTheHistoryWhenTheCurrentJpegIsHiddenAsAfterLifecycleExpiration() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    var stored = STORAGE.putMultipart(key(fixture, id), JPEG, () -> {});
    publishAndAwaitReceipt(fixture, id, stored.partStoredAt());
    awaitState(id, "recebida");
    assertThat(download(id, professorA()).statusCode()).isEqualTo(200);

    // A fixture simula o efeito da expiração da versão corrente no bucket descartável.
    STORAGE.hideCurrentVersion(key(fixture, id));

    assertThat(download(id, professorA()).statusCode()).isEqualTo(500);
    awaitState(id, "recebida");
  }

  @Test
  void waitsForTheAutomaticEndWhenTheDeadlineHasElapsed() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    var print = event(fixture, 1, id, SHA);
    awaitState(id, "pendente");
    var deadline = Instant.now().minusSeconds(3).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
    jdbc.update(
        "UPDATE sessoes_avaliacao SET horario_limite = ? WHERE id = ?",
        Timestamp.from(deadline),
        UUID.fromString(fixture.session().id()));
    var stored = STORAGE.putMultipart(key(fixture, id), JPEG, () -> {});
    jdbc.update(
        "UPDATE eventos SET ocorrido_em = ? WHERE id = ?",
        Timestamp.from(deadline.minusSeconds(1)),
        UUID.fromString(print.get("id").toString()));
    publishAndAwaitReceipt(fixture, id, deadline.minusSeconds(1));
    runPendingChecks(Instant.now());
    awaitState(id, "pendente");
    jdbc.update(
        """
        UPDATE sessoes_avaliacao
           SET status = 'finalizada', tipo_encerramento = 'horario_limite', finalizado_em = horario_limite
         WHERE id = ?
        """,
        UUID.fromString(fixture.session().id()));
    runPendingChecks(Instant.now());
    awaitState(id, "recebida_com_atraso");
    assertThat(stored.lastModified()).isAfter(deadline);
  }

  private Instant moveFixtureEnd(Fixture fixture, Map<String, Object> print, Instant when) {
    var end = when.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    jdbc.update(
        "UPDATE sessoes_avaliacao SET finalizado_em = ? WHERE id = ?",
        Timestamp.from(end),
        UUID.fromString(fixture.session().id()));
    jdbc.update(
        "UPDATE eventos SET ocorrido_em = ? WHERE id = ?",
        Timestamp.from(end.minusSeconds(1)),
        UUID.fromString(print.get("id").toString()));
    return end;
  }

  private void publishAndAwaitReceipt(Fixture fixture, UUID id, Instant journalTime) {
    publish(id, receipt(fixture, id, SHA, journalTime, true));
    await()
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForObject(
                            "SELECT count(*) FROM avisos_evidencias WHERE evidencia_id = ?",
                            Integer.class,
                            id))
                    .isOne());
  }

  @Test
  void readsEffectiveEndEvenWhenSessionWasAlreadyLoadedInTheTransaction() throws Exception {
    var fixture = openSession();
    var id = UUID.fromString(fixture.session().id());
    var loaded = new CompletableFuture<Void>();
    var closed = new CompletableFuture<Void>();
    var result =
        CompletableFuture.supplyAsync(
            () ->
                new TransactionTemplate(transactions)
                    .execute(
                        ignored -> {
                          assertThat(sessions.findMonitoringState(id).orElseThrow().endedAt())
                              .isNull();
                          loaded.complete(null);
                          closed.orTimeout(10, TimeUnit.SECONDS).join();
                          return sessions.lockSessionEnd(id);
                        }));
    loaded.get(10, TimeUnit.SECONDS);
    try {
      api.end(fixture.session());
    } finally {
      closed.complete(null);
    }
    assertThat(result.get(10, TimeUnit.SECONDS)).isPresent();
  }

  @Test
  void storageFailureIsScopedToDownloadsAndRecovers() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    event(fixture, 1, id, SHA);
    publish(id, receipt(fixture, id, SHA, Instant.now(), false));
    awaitState(id, "recebida");
    assertThat(download(id, professorA()).statusCode()).isEqualTo(500);
    STORAGE.put(key(fixture, id), new byte[] {1, 2, 3});
    assertThat(download(id, professorA()).statusCode()).isEqualTo(500);
    STORAGE.put(key(fixture, id), JPEG);
    STORAGE.pause();
    try {
      var response = download(id, professorA());
      assertThat(response.statusCode()).isEqualTo(503);
      assertThat(response.headers().firstValue("Retry-After")).hasValue("10");
      assertThat(download(id, professorB()).statusCode()).isEqualTo(403);
      var next = UUID.randomUUID();
      event(fixture, 2, next, SHA);
      publish(next, receipt(fixture, next, SHA, Instant.now(), false));
      awaitState(next, "recebida");
    } finally {
      STORAGE.unpause();
    }
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() -> assertThat(download(id, professorA()).statusCode()).isEqualTo(200));
  }

  @Test
  void rabbitWaitsFiveAndFifteenSecondsAndDeadLettersWithoutFourthDelivery() throws Exception {
    var fixture = openSession();
    var id = UUID.randomUUID();
    var deliveries = new CopyOnWriteArrayList<Delivery>();
    doAnswer(
            invocation -> {
              Message incoming = invocation.getArgument(0);
              if (id.toString().equals(incoming.getMessageProperties().getMessageId())) {
                Object header = incoming.getMessageProperties().getHeader("x-delivery-count");
                deliveries.add(
                    new Delivery(
                        header instanceof Number count ? count.intValue() : 0, System.nanoTime()));
              }
              return invocation.callRealMethod();
            })
        .when(listener)
        .onMessage(any(), any());
    jdbc.execute(
        """
        CREATE FUNCTION fail_t23_receipt() RETURNS trigger AS $$
        BEGIN
          RAISE EXCEPTION 'synthetic temporary failure';
        END;
        $$ LANGUAGE plpgsql
        """);
    jdbc.execute(
        """
        CREATE TRIGGER fail_t23_receipt BEFORE INSERT ON avisos_evidencias
        FOR EACH ROW WHEN (NEW.evidencia_id = '%s') EXECUTE FUNCTION fail_t23_receipt()
        """
            .formatted(id));
    try {
      publish(id, receipt(fixture, id, SHA, Instant.now(), false));
      var deadLetter = awaitDlq(id, Duration.ofSeconds(35));
      assertThat(deadLetter.getMessageProperties().getHeaders())
          .containsEntry("x-first-death-reason", "delivery_limit");
      await()
          .during(Duration.ofMillis(800))
          .atMost(Duration.ofSeconds(4))
          .untilAsserted(
              () -> assertThat(deliveries).extracting(Delivery::count).containsExactly(0, 1, 2));
      assertThat(Duration.ofNanos(deliveries.get(1).nanos() - deliveries.get(0).nanos()))
          .isGreaterThanOrEqualTo(Duration.ofSeconds(5));
      assertThat(Duration.ofNanos(deliveries.get(2).nanos() - deliveries.get(1).nanos()))
          .isGreaterThanOrEqualTo(Duration.ofSeconds(15));
      assertThat(count("SELECT COUNT(*) FROM avisos_evidencias WHERE evidencia_id = ?", id))
          .isZero();
    } finally {
      jdbc.execute("DROP TRIGGER fail_t23_receipt ON avisos_evidencias");
      jdbc.execute("DROP FUNCTION fail_t23_receipt()");
    }
    var invalid = UUID.randomUUID();
    publish(invalid, "{\"evidence_id\":");
    assertThat(awaitDlq(invalid, Duration.ofSeconds(4)).getMessageProperties().getHeaders())
        .containsEntry("x-first-death-reason", "rejected");
  }

  private record Delivery(int count, long nanos) {}

  private record Fixture(Session session, Enrolled enrolled, SimulatedClient client) {}

  private Fixture openSession() throws Exception {
    var session = api.createSession(MonitoringApi.PRESET_NO_AI);
    var enrolled = api.enrollAndApprove(session);
    api.start(session);
    return new Fixture(session, enrolled, api.client(enrolled));
  }

  private static SimulatedClient.Draft draft(UUID id, String hash) {
    return SimulatedClient.Draft.alert("network_changed", null, Map.of()).withPrint(id, hash);
  }

  private Map<String, Object> event(Fixture fixture, int sequence, UUID id, String hash)
      throws Exception {
    var print = fixture.client().signed(sequence, draft(id, hash));
    var response = api.events(fixture.enrolled(), SimulatedClient.batch(print));
    assertThat(response.statusCode()).as(response.body()).isEqualTo(202);
    return print;
  }

  private static String key(Fixture f, UUID id) {
    return "sessoes/%s/%s/%s.jpg".formatted(f.session().id(), f.enrolled().participationId(), id);
  }

  private static String receipt(Fixture f, UUID id, String hash, Instant at, boolean verified) {
    var connection = verified ? ",\"connection_id\":\"" + f.enrolled().connectionId() + "\"" : "";
    return """
        {"evidence_id":"%s","storage_key":"%s","sha256":"%s","size_bytes":%d,"received_at":"%s"%s}
        """
        .formatted(id, key(f, id), hash, JPEG.length, at, connection);
  }

  private static void publish(UUID id, String body) {
    BROKER
        .admin()
        .send(
            "argos.evidencias",
            EvidenceReceiptListener.QUEUE,
            MessageBuilder.withBody(body.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .setContentType("application/json")
                .setMessageId(id.toString())
                .build());
  }

  private static Message awaitDlq(UUID id, Duration max) {
    var observed = new AtomicReference<Message>();
    await()
        .atMost(max)
        .until(
            () -> {
              observed.set(BROKER.take(DLQ, id.toString()));
              return observed.get() != null;
            });
    return observed.get();
  }

  private void awaitState(UUID id, String status) {
    await()
        .atMost(Duration.ofSeconds(15))
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForList(
                            "SELECT status_evidencia::text FROM evidencias WHERE id = ?",
                            String.class,
                            id))
                    .containsExactly(status));
  }

  private long count(String query, UUID... args) {
    return jdbc.queryForObject(query, Long.class, (Object[]) args);
  }

  private long alertCount(String type, UUID evidence) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM eventos WHERE tipo_evento = ? AND dados_evento->>'evidence_id' = ?",
        Long.class,
        type,
        evidence.toString());
  }

  private HttpResponse<byte[]> download(UUID id, String token) throws Exception {
    var request =
        HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + "/api/v1/evidence/" + id + "/content"))
            .timeout(Duration.ofSeconds(10));
    if (token != null) {
      request.header("Authorization", "Bearer " + token);
    }
    return HttpClient.newHttpClient()
        .send(request.GET().build(), HttpResponse.BodyHandlers.ofByteArray());
  }

  private SseStream openStream(Fixture fixture) throws Exception {
    return SseStream.open(port, fixture.session().id(), professorA());
  }

  private static String professorB() {
    return MonitoringApi.token("t23-professor-b", "300009", "Professor B", "professor");
  }

  private static String coordinator() {
    return MonitoringApi.token("t23-coordinator", "300010", "Coordenador", "coordenador");
  }
}
