package br.edu.argos.participation.usecases;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Instante das gravações, na precisão do {@code TIMESTAMPTZ} (como na SPEC-011). */
final class ParticipationClock {

  private ParticipationClock() {}

  static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }
}
