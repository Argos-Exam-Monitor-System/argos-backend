package br.edu.argos.monitoring.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

/** Esperas do consumidor pelo {@code x-delivery-count} (MQ-RT-18; SPEC-015, seção 7.5). */
class RetryDelaysTest {

  @Test
  void waitsFiveAndFifteenSecondsBeforeTheFirstTwoRequeues() {
    var delays = RetryDelays.parse("5s,15s");

    assertThat(delays.before(0)).isEqualTo(Duration.ofSeconds(5));
    assertThat(delays.before(1)).isEqualTo(Duration.ofSeconds(15));
    assertThat(delays.before(2)).isZero();
    assertThat(delays.before(-1)).isZero();
  }

  @Test
  void acceptsMillisecondsAndIsoDurations() {
    var delays = RetryDelays.parse(" 200ms , PT0.5S ,");

    assertThat(delays.before(0)).isEqualTo(Duration.ofMillis(200));
    assertThat(delays.before(1)).isEqualTo(Duration.ofMillis(500));
  }

  @Test
  void rejectsAValueWithoutUnit() {
    assertThatThrownBy(() -> RetryDelays.parse("5")).isInstanceOf(IllegalArgumentException.class);
  }
}
