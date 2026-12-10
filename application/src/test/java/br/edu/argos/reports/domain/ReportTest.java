package br.edu.argos.reports.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import br.edu.argos.reports.domain.ReportCompletion.Outcome;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Tabela de transições da conclusão (API-R-02; SPEC-022, seção 7.7). */
class ReportTest {

  private static final Instant REQUESTED = Instant.parse("2026-12-03T15:10:00Z");
  private static final Instant NOW = Instant.parse("2026-12-03T15:10:05Z");
  private static final PdfFile PDF = new PdfFile("relatorios/s/r.pdf", "a".repeat(64), 2);

  @ParameterizedTest(name = "{0} + {1} → {2}")
  @CsvSource({
    "PENDING, PROCESSING, PROCESSING",
    "PENDING, READY, READY",
    "PENDING, FAILED, FAILED",
    "PROCESSING, PROCESSING, ",
    "PROCESSING, READY, READY",
    "PROCESSING, FAILED, FAILED",
    "READY, PROCESSING, ",
    "READY, READY, ",
    "READY, FAILED, ",
    "FAILED, PROCESSING, ",
    "FAILED, READY, ",
    "FAILED, FAILED, "
  })
  void onlyMovesForward(ReportStatus from, Outcome outcome, ReportStatus to) {
    var result = report(from).apply(completion(outcome, null), NOW);

    assertThat(result.map(Report::status).orElse(null)).isEqualTo(to);
  }

  @Test
  void recordsTheGenerationData() {
    var processing = report(ReportStatus.PENDING).apply(completion(Outcome.PROCESSING, null), NOW);
    var ready =
        processing.orElseThrow().apply(completion(Outcome.READY, null), NOW.plusSeconds(30));

    assertThat(processing.orElseThrow().processingStartedAt()).isEqualTo(NOW);
    assertThat(ready.orElseThrow().processingStartedAt()).isEqualTo(NOW);
    assertThat(ready.orElseThrow().generatedAt()).isEqualTo(NOW.plusSeconds(30));
    assertThat(ready.orElseThrow().pdf()).isEqualTo(PDF);
    assertThat(ready.orElseThrow().error()).isNull();
  }

  @Test
  void keepsTheReasonOfTheFailureWithinTheColumn() {
    var defaulted = report(ReportStatus.PENDING).apply(completion(Outcome.FAILED, " "), NOW);
    var truncated =
        report(ReportStatus.PENDING).apply(completion(Outcome.FAILED, "y".repeat(501)), NOW);

    assertThat(defaulted.orElseThrow().error()).isEqualTo(Report.DEFAULT_ERROR);
    assertThat(truncated.orElseThrow().error()).hasSize(Report.MAX_ERROR_LENGTH);
    assertThat(truncated.orElseThrow().pdf()).isNull();
  }

  @Test
  void individualReportNeedsAParticipation() {
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                Report.requested(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    null,
                    ReportType.INDIVIDUAL,
                    UUID.randomUUID(),
                    REQUESTED));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                Report.requested(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    ReportType.GENERAL,
                    UUID.randomUUID(),
                    REQUESTED));
  }

  @Test
  void expectsThePdfUnderTheSessionFolder() {
    var report = report(ReportStatus.PENDING);

    assertThat(report.expectedStorageKey())
        .isEqualTo("relatorios/" + report.sessionId() + "/" + report.id() + ".pdf");
  }

  private static Report report(ReportStatus status) {
    var requested =
        Report.requested(
            UUID.randomUUID(),
            UUID.randomUUID(),
            null,
            ReportType.GENERAL,
            UUID.randomUUID(),
            REQUESTED);
    return new Report(
        requested.id(),
        requested.sessionId(),
        null,
        ReportType.GENERAL,
        requested.requestedBy(),
        REQUESTED,
        status,
        null,
        null,
        null,
        null);
  }

  private static ReportCompletion completion(Outcome outcome, String error) {
    return new ReportCompletion(
        UUID.randomUUID(), outcome, outcome == Outcome.READY ? PDF : null, error, null);
  }
}
