package br.edu.argos.monitoring.usecases;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.monitoring.domain.SequenceGap;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Prazo das lacunas (SPEC-015, P-04): contado de quando a lacuna aparece, e não do recebimento,
 * para não gerar alerta com a fila parada (MQ-003, MQ-005).
 */
class SequenceGapWatchTest {

  private static final UUID CONNECTION = UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f");
  private static final Duration GRACE = Duration.ofSeconds(60);
  private static final Instant T0 = Instant.parse("2026-12-03T13:05:00Z");

  @Test
  void aGapIsDueOnlyAfterStayingOpenForTheGracePeriod() {
    var watch = new SequenceGapWatch();
    var gap = new SequenceGap(3, 4);

    assertThat(watch.due(CONNECTION, List.of(gap), T0, GRACE)).isEmpty();
    assertThat(watch.due(CONNECTION, List.of(gap), T0.plusSeconds(59), GRACE)).isEmpty();
    assertThat(watch.due(CONNECTION, List.of(gap), T0.plusSeconds(60), GRACE)).containsExactly(gap);
  }

  @Test
  void aClosedGapIsForgottenAndARepeatedOneStartsOver() {
    var watch = new SequenceGapWatch();
    var gap = new SequenceGap(3, 4);
    watch.due(CONNECTION, List.of(gap), T0, GRACE);

    assertThat(watch.due(CONNECTION, List.of(), T0.plusSeconds(30), GRACE)).isEmpty();
    assertThat(watch.due(CONNECTION, List.of(gap), T0.plusSeconds(61), GRACE)).isEmpty();
  }

  @Test
  void stopsWatchingConnectionsWithoutRecentBatches() {
    var watch = new SequenceGapWatch();
    var other = UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e6a");
    watch.processed(CONNECTION, T0);
    watch.seed(List.of(other, CONNECTION), T0.plusSeconds(10));

    assertThat(watch.needsSeed()).isFalse();
    assertThat(watch.watched(T0.plusSeconds(60), Duration.ofSeconds(55))).containsExactly(other);
    assertThat(watch.watched(T0.plusSeconds(600), Duration.ofSeconds(55))).isEmpty();
  }
}
