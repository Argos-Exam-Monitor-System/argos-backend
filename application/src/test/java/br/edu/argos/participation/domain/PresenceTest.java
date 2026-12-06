package br.edu.argos.participation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Regra dos 15 segundos (RNF-31; SPEC-014, seção 7.6, Q-14). */
class PresenceTest {

  private static final Instant T0 = Instant.parse("2026-12-03T13:00:00Z");

  @Test
  void exactlyFifteenSecondsIsStillPresent() {
    assertThat(Presence.isLost(T0, T0.plusSeconds(15))).isFalse();
    assertThat(Presence.isLost(T0, T0.plusSeconds(15).plusNanos(1_000))).isTrue();
    assertThat(Presence.isLost(T0, T0.plusSeconds(3))).isFalse();
    assertThat(Presence.disconnectedAt(T0)).isEqualTo(T0.plusSeconds(15));
  }

  @Test
  void countsFromTheLatestOfSignalStartAndApproval() {
    var signal = T0;
    var start = T0.plusSeconds(60);
    var approval = T0.plusSeconds(120);

    assertThat(Presence.reference(signal, start, approval)).isEqualTo(approval);
    assertThat(Presence.reference(signal, approval, start)).isEqualTo(approval);
    assertThat(Presence.reference(approval, start, signal)).isEqualTo(approval);
    assertThat(Presence.reference(signal, null, null)).isEqualTo(signal);
    assertThat(Presence.reference(signal, start, null)).isEqualTo(start);
    assertThatThrownBy(() -> Presence.reference(null, start, approval))
        .isInstanceOf(NullPointerException.class);
  }
}
