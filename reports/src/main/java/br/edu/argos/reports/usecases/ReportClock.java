package br.edu.argos.reports.usecases;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Instante das gravações, na precisão do {@code TIMESTAMPTZ} (como na SPEC-010). */
final class ReportClock {

  private ReportClock() {}

  static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }
}
