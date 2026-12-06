package br.edu.argos.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.awaitility.Awaitility.await;

import br.edu.argos.persistence.report.ReportGenerationReservations;
import br.edu.argos.persistence.report.ReportGenerationReservations.Acquisition;
import br.edu.argos.persistence.report.ReportGenerationReservations.Completion;
import br.edu.argos.persistence.report.ReportGenerationReservations.Concluded;
import br.edu.argos.persistence.report.ReportGenerationReservations.Finalization;
import br.edu.argos.persistence.report.ReportGenerationReservations.Granted;
import br.edu.argos.persistence.report.ReportGenerationReservations.Occupied;
import br.edu.argos.persistence.report.ReportGenerationReservations.Pdf;
import br.edu.argos.persistence.report.ReportGenerationReservations.Ready;
import br.edu.argos.persistence.report.ReportGenerationReservations.Reason;
import br.edu.argos.persistence.report.ReportGenerationReservations.Rejected;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class ReportGenerationReservationsIntegrationTest {
  private static final Duration LEASE = Duration.ofMinutes(1);

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  private static JdbcTemplate jdbc;
  private static JdbcTransactionManager manager;
  private static RelationalFixtures fixtures;
  private static ReportGenerationReservations first;
  private static ReportGenerationReservations second;

  @BeforeAll
  static void migrate() {
    var dataSource =
        new DriverManagerDataSource(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    Flyway.configure().dataSource(dataSource).load().migrate();
    jdbc = new JdbcTemplate(dataSource);
    manager = new JdbcTransactionManager(dataSource);
    fixtures = new RelationalFixtures(jdbc);
    first = new ReportGenerationReservations(jdbc, manager);
    second = new ReportGenerationReservations(jdbc, manager);
  }

  @Test
  void grantsOnlyOneOfTwoConcurrentAcquisitionsOnSeparateConnections() throws Exception {
    var report = createReport();
    var outcomes =
        race(
            report.id(),
            () -> first.acquire(report.id(), UUID.randomUUID(), LEASE),
            () -> second.acquire(report.id(), UUID.randomUUID(), LEASE));
    assertThat(outcomes).filteredOn(Granted.class::isInstance).hasSize(1);
    assertThat(outcomes).filteredOn(Occupied.class::isInstance).hasSize(1);
  }

  @Test
  void repeatsAcquisitionWithoutExtendingAndCanRenewOrRelease() {
    var report = createReport();
    var attempt = UUID.randomUUID();
    var grant = granted(first.acquire(report.id(), attempt, LEASE));
    assertThat(second.acquire(report.id(), attempt, LEASE.multipliedBy(2))).isEqualTo(grant);

    var renewed = second.renew(report.id(), grant.lease(), LEASE.multipliedBy(2));
    assertThat(renewed.expiresAt()).isAfter(grant.lease().expiresAt());
    assertThat(renewed.token()).isEqualTo(grant.lease().token());
    assertThat(renewed.version()).isEqualTo(grant.lease().version());
    first.release(report.id(), renewed);
    var next = granted(second.acquire(report.id(), UUID.randomUUID(), LEASE));
    assertThat(next.lease().version()).isEqualTo(2);
    assertThat(next.lease().token()).isNotEqualTo(renewed.token());
    rejected(Reason.LOST, () -> first.release(report.id(), renewed));
  }

  @Test
  void takesDatabaseTimeAfterWaitingForTheLock() throws Exception {
    var report = createReport();
    var original = granted(first.acquire(report.id(), UUID.randomUUID(), LEASE));
    try (var executor = Executors.newSingleThreadExecutor()) {
      var waiting =
          new TransactionTemplate(manager)
              .execute(
                  status -> {
                    lockReport(report.id());
                    var acquire =
                        executor.submit(
                            () -> second.acquire(report.id(), UUID.randomUUID(), LEASE));
                    awaitLockWaiters(1);
                    // Make the expiry fall between the competitor's transaction start and lock
                    // grant.
                    jdbc.update(
                        "UPDATE reservas_geracao_relatorio SET expira_em = clock_timestamp()"
                            + " WHERE report_id = ?",
                        report.id());
                    return acquire;
                  });
      var next = granted(waiting.get(10, TimeUnit.SECONDS));
      assertThat(next.lease().version()).isEqualTo(original.lease().version() + 1);
    }
  }

  @Test
  void resumesImmutableFinalizationAndRejectsStaleOwner() {
    var report = createReport();
    var a = granted(first.acquire(report.id(), UUID.randomUUID(), LEASE)).lease();
    var finalization =
        first.startFinalization(report.id(), a, "temporario", "version-a", report.pdf());
    expire(report.id());
    var takeover = granted(second.acquire(report.id(), UUID.randomUUID(), LEASE));
    var b = takeover.lease();
    assertThat(b.version()).isEqualTo(a.version() + 1);
    assertThat(b.token()).isNotEqualTo(a.token());
    assertThat(takeover.finalization()).isEqualTo(finalization);
    assertThat(second.startFinalization(report.id(), b, "temporario", "version-a", report.pdf()))
        .isEqualTo(finalization);
    rejected(
        Reason.CONFLICT,
        () -> second.startFinalization(report.id(), b, "temporario", "version-b", report.pdf()));

    var ready = new Ready(finalization.id(), "definitive-version", report.pdf());
    rejected(Reason.LOST, () -> first.renew(report.id(), a, LEASE));
    rejected(Reason.LOST, () -> first.release(report.id(), a));
    rejected(Reason.LOST, () -> first.authorizeReady(report.id(), a, ready));
    rejected(Reason.LOST, () -> first.authorizeFailed(report.id(), a, 2, "Falha"));
    rejected(Reason.FINALIZATION_STARTED, () -> second.authorizeFailed(report.id(), b, 2, "Falha"));

    var completion = second.authorizeReady(report.id(), b, ready);
    expire(report.id());
    assertThat(first.authorizeReady(report.id(), b, ready)).isEqualTo(completion);
    assertThat(first.acquire(report.id(), UUID.randomUUID(), LEASE))
        .isEqualTo(new Concluded(completion));
    rejected(Reason.LOST, () -> first.authorizeReady(report.id(), a, ready));
    rejected(
        Reason.CONFLICT,
        () ->
            second.authorizeReady(
                report.id(), b, new Ready(finalization.id(), "other", report.pdf())));
  }

  @Test
  void verifiesReadyMatchesTheRegisteredPdfAndKeepsPublicStatusUntouched() {
    var report = createReport();
    var lease = granted(first.acquire(report.id(), UUID.randomUUID(), LEASE)).lease();
    rejected(
        Reason.CONFLICT,
        () ->
            first.authorizeReady(
                report.id(), lease, new Ready(UUID.randomUUID(), "v", report.pdf())));
    var finalization = first.startFinalization(report.id(), lease, "temporario", "v", report.pdf());
    var differentPdf = new Pdf(report.pdf().storageKey(), "b".repeat(64), 50, 2);
    rejected(
        Reason.CONFLICT,
        () ->
            first.authorizeReady(
                report.id(), lease, new Ready(finalization.id(), "v", differentPdf)));
    first.authorizeReady(report.id(), lease, new Ready(finalization.id(), "v", report.pdf()));
    assertThat(
            jdbc.queryForObject(
                "SELECT status_geracao::text FROM relatorios WHERE id = ?",
                String.class,
                report.id()))
        .isEqualTo("pendente");
  }

  @Test
  void failedRequiresLastDeliveryAndReplaysOnlyTheSameAuthorization() {
    var report = createReport();
    var lease = granted(first.acquire(report.id(), UUID.randomUUID(), LEASE)).lease();
    rejected(Reason.NOT_LAST_DELIVERY, () -> first.authorizeFailed(report.id(), lease, 1, "Falha"));
    var failed = first.authorizeFailed(report.id(), lease, 2, "Falha");
    assertThat(second.authorizeFailed(report.id(), lease, 2, "Falha")).isEqualTo(failed);
    rejected(Reason.CONFLICT, () -> second.authorizeFailed(report.id(), lease, 2, "Outro erro"));
    rejected(
        Reason.CONFLICT,
        () -> second.startFinalization(report.id(), lease, "temporario", "v", report.pdf()));
  }

  @Test
  void serializesStartingFinalizationAgainstAuthorizingFailed() throws Exception {
    var report = createReport();
    var attempt = UUID.randomUUID();
    var lease = granted(first.acquire(report.id(), attempt, LEASE)).lease();
    var outcomes =
        race(
            report.id(),
            () -> first.startFinalization(report.id(), lease, "temporario", "v", report.pdf()),
            () -> second.authorizeFailed(report.id(), lease, 2, "Falha"));

    if (outcomes.getFirst() instanceof Finalization finalization) {
      assertThat(outcomes.getLast()).isEqualTo(Reason.FINALIZATION_STARTED);
      assertThat(granted(second.acquire(report.id(), attempt, LEASE)).finalization())
          .isEqualTo(finalization);
    } else {
      assertThat(outcomes.getFirst()).isEqualTo(Reason.CONFLICT);
      assertThat(outcomes.getLast()).isInstanceOf(Completion.class);
      assertThat(second.acquire(report.id(), UUID.randomUUID(), LEASE))
          .isEqualTo(new Concluded((Completion) outcomes.getLast()));
    }
  }

  @Test
  void rejectsCompletionWithoutAnActiveReservation() {
    var report = createReport();
    var lease = new ReportGenerationReservations.Lease(UUID.randomUUID(), 1, null);
    var ready = new Ready(UUID.randomUUID(), "v", report.pdf());

    rejected(Reason.LOST, () -> first.authorizeReady(report.id(), lease, ready));
    rejected(Reason.LOST, () -> first.authorizeFailed(report.id(), lease, 2, "Falha"));
    assertThat(first.inspect(report.id()).completion()).isNull();
  }

  @Test
  void rejectsMissingOrAlreadyTerminalReports() {
    rejected(
        Reason.UNKNOWN_REPORT, () -> first.acquire(UUID.randomUUID(), UUID.randomUUID(), LEASE));
    var report = createReport();
    jdbc.update("UPDATE relatorios SET status_geracao = 'pronto' WHERE id = ?", report.id());
    rejected(Reason.INELIGIBLE, () -> first.acquire(report.id(), UUID.randomUUID(), LEASE));
  }

  private static List<Object> race(UUID reportId, Callable<?> a, Callable<?> b) throws Exception {
    try (var executor = Executors.newFixedThreadPool(2)) {
      var futures =
          new TransactionTemplate(manager)
              .execute(
                  status -> {
                    lockReport(reportId);
                    var results =
                        List.of(executor.submit(() -> result(a)), executor.submit(() -> result(b)));
                    awaitLockWaiters(2);
                    return results;
                  });
      return List.of(
          futures.getFirst().get(10, TimeUnit.SECONDS),
          futures.getLast().get(10, TimeUnit.SECONDS));
    }
  }

  private static Object result(Callable<?> operation) throws Exception {
    try {
      return operation.call();
    } catch (Rejected rejection) {
      return rejection.reason();
    }
  }

  private static void awaitLockWaiters(int count) {
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForObject(
                            """
                    SELECT count(*) FROM pg_stat_activity
                    WHERE datname = current_database() AND wait_event_type = 'Lock'
                        AND query LIKE 'SELECT sessao_id, status_geracao%FOR UPDATE'
                    """,
                            Integer.class))
                    .isEqualTo(count));
  }

  private static void lockReport(UUID id) {
    jdbc.queryForObject("SELECT id FROM relatorios WHERE id = ? FOR UPDATE", UUID.class, id);
  }

  private static void expire(UUID id) {
    jdbc.update(
        "UPDATE reservas_geracao_relatorio SET expira_em = clock_timestamp() WHERE report_id = ?",
        id);
  }

  private static void rejected(Reason reason, ThrowingCallable operation) {
    assertThatExceptionOfType(Rejected.class)
        .isThrownBy(operation)
        .satisfies(error -> assertThat(error.reason()).isEqualTo(reason));
  }

  private static Granted granted(Acquisition result) {
    assertThat(result).isInstanceOf(Granted.class);
    return (Granted) result;
  }

  private static ReportFixture createReport() {
    var session = fixtures.standaloneSession();
    var report = fixtures.report(session, null, fixtures.user(), "geral");
    return new ReportFixture(
        report,
        new Pdf("relatorios/" + session + "/" + report + ".pdf", RelationalFixtures.HASH, 50, 2));
  }

  private record ReportFixture(UUID id, Pdf pdf) {}
}
