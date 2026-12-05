package br.edu.argos.sessions.usecases;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Instante das gravações, na precisão do {@code TIMESTAMPTZ} (como na SPEC-010). */
public final class SessionClock {

  private SessionClock() {}

  public static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }
}
