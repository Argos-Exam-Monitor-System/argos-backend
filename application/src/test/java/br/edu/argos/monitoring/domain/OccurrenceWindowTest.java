package br.edu.argos.monitoring.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Janela de ocorrência (RNF-24; SPEC-015, seção 7.3, Q-02). */
class OccurrenceWindowTest {

  private static final Duration TOLERANCE = Duration.ofSeconds(5);
  private static final Instant STARTED = Instant.parse("2026-12-03T13:00:00Z");
  private static final Instant RECEIVED = Instant.parse("2026-12-03T13:30:00Z");

  @Test
  void openConnectionAcceptsFromTheStartUntilTheReceptionWithTolerance() {
    var window = OccurrenceWindow.of(STARTED, null, RECEIVED, TOLERANCE);

    assertThat(window.contains(STARTED.minusSeconds(5))).isTrue();
    assertThat(window.contains(STARTED.minusSeconds(6))).isFalse();
    assertThat(window.contains(RECEIVED.plusSeconds(5))).isTrue();
    assertThat(window.contains(RECEIVED.plusSeconds(6))).isFalse();
  }

  @Test
  void endedConnectionAcceptsUntilTheEndOnly() {
    var ended = Instant.parse("2026-12-03T13:20:00Z");
    var window = OccurrenceWindow.of(STARTED, ended, RECEIVED, TOLERANCE);

    assertThat(window.contains(ended.minusSeconds(1))).isTrue();
    assertThat(window.contains(ended)).isTrue();
    assertThat(window.contains(ended.plusMillis(1))).isFalse();
  }

  @Test
  void receptionBeforeTheEndLimitsTheWindow() {
    var ended = Instant.parse("2026-12-03T14:00:00Z");
    var window = OccurrenceWindow.of(STARTED, ended, RECEIVED, TOLERANCE);

    assertThat(window.latest()).isEqualTo(RECEIVED.plus(TOLERANCE));
  }
}
