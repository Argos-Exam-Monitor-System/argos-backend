package br.edu.argos.realtime.usecases;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Ordem por sessão e independência entre sessões das atualizações do stream (SPEC-018, Q-05). */
class SessionLanesTest {

  @Test
  void runsTheUpdatesOfOneSessionInSubmissionOrder() throws Exception {
    var lanes = new SessionLanes(Executors.newVirtualThreadPerTaskExecutor());
    var session = UUID.randomUUID();
    var seen = new CopyOnWriteArrayList<Integer>();
    var done = new CountDownLatch(1_000);

    for (var i = 0; i < 1_000; i++) {
      var value = i;
      lanes.submit(
          session,
          () -> {
            seen.add(value);
            done.countDown();
          });
    }

    assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
    assertThat(seen).isEqualTo(IntStream.range(0, 1_000).boxed().toList());
  }

  @Test
  void aSlowSessionDoesNotHoldAnother() throws Exception {
    var lanes = new SessionLanes(Executors.newVirtualThreadPerTaskExecutor());
    var release = new CountDownLatch(1);
    var other = new CountDownLatch(1);

    lanes.submit(UUID.randomUUID(), () -> await(release));
    lanes.submit(UUID.randomUUID(), other::countDown);

    assertThat(other.await(5, TimeUnit.SECONDS)).isTrue();
    release.countDown();
  }

  @Test
  void aFailingUpdateDoesNotStopTheNextOnes() throws Exception {
    var lanes = new SessionLanes(Executors.newVirtualThreadPerTaskExecutor());
    var session = UUID.randomUUID();
    var seen = new CopyOnWriteArrayList<String>();
    var done = new CountDownLatch(1);

    lanes.submit(
        session,
        () -> {
          throw new IllegalStateException("falha sintética");
        });
    lanes.submit(
        session,
        () -> {
          seen.add("seguinte");
          done.countDown();
        });

    assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
    assertThat(seen).isEqualTo(List.of("seguinte"));
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await(10, TimeUnit.SECONDS);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
  }
}
