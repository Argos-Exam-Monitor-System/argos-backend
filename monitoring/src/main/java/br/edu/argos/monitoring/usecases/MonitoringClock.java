package br.edu.argos.monitoring.usecases;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Horário da API, com a precisão do {@code TIMESTAMPTZ} do PostgreSQL. */
final class MonitoringClock {

  private MonitoringClock() {}

  static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }
}
