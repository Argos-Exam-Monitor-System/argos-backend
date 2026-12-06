package br.edu.argos.realtime.http.stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Fila por inscrição do stream (SPEC-018, Q-05): envio em ordem e limite sem bloquear quem publica.
 */
class SubscriptionTest {

  @Test
  void sendsTheFramesInOrder() {
    var emitter = new RecordingEmitter(new CountDownLatch(0));
    var subscription = new Subscription(UUID.randomUUID(), emitter, 10, closed -> {});
    subscription.start();

    for (var i = 0; i < 5; i++) {
      subscription.offer(Subscription.Frame.message("evento", "id-" + i, "{\"n\":" + i + "}"));
    }

    await().atMost(Duration.ofSeconds(5)).until(() -> emitter.sent.size() == 5);
    for (var i = 0; i < 5; i++) {
      assertThat(emitter.sent.get(i))
          .contains("event:evento\n", "id:id-" + i + "\n", "{\"n\":" + i + "}");
    }
  }

  @Test
  void aFullQueueClosesTheSubscriptionWithoutBlocking() throws Exception {
    var blocked = new CountDownLatch(1);
    var emitter = new RecordingEmitter(blocked);
    var closes = new AtomicInteger();
    var subscription =
        new Subscription(UUID.randomUUID(), emitter, 2, closed -> closes.incrementAndGet());
    subscription.start();

    // A primeira mensagem fica presa no envio; duas cabem na fila; a quarta não cabe.
    subscription.offer(Subscription.Frame.comment(" um"));
    await().atMost(Duration.ofSeconds(5)).until(() -> emitter.attempts.get() == 1);
    subscription.offer(Subscription.Frame.comment(" dois"));
    subscription.offer(Subscription.Frame.comment(" três"));
    subscription.offer(Subscription.Frame.comment(" quatro"));

    assertThat(closes.get()).isEqualTo(1);
    assertThat(emitter.completed).isTrue();
    subscription.offer(Subscription.Frame.comment(" cinco"));
    subscription.close(true);
    assertThat(closes.get()).isEqualTo(1);
    blocked.countDown();
  }

  @Test
  void aSendFailureClosesTheSubscription() {
    var emitter =
        new SseEmitter() {
          @Override
          public void send(SseEventBuilder builder) throws IOException {
            throw new IOException("cliente foi embora");
          }
        };
    var closes = new AtomicInteger();
    var subscription =
        new Subscription(UUID.randomUUID(), emitter, 10, closed -> closes.incrementAndGet());
    subscription.start();

    subscription.offer(Subscription.Frame.comment(" keep-alive"));

    await().atMost(Duration.ofSeconds(5)).until(() -> closes.get() == 1);
  }

  /** Emitter que guarda o texto de cada envio e pode segurar o primeiro. */
  private static final class RecordingEmitter extends SseEmitter {
    private final CountDownLatch release;
    private final CopyOnWriteArrayList<String> sent = new CopyOnWriteArrayList<>();
    private final AtomicInteger attempts = new AtomicInteger();
    private volatile boolean completed;

    RecordingEmitter(CountDownLatch release) {
      this.release = release;
    }

    @Override
    public void send(SseEventBuilder builder) throws IOException {
      if (attempts.incrementAndGet() == 1) {
        try {
          release.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
          Thread.currentThread().interrupt();
          throw new IOException(interrupted);
        }
      }
      var text = new StringBuilder();
      builder.build().forEach(part -> text.append(part.getData()));
      sent.add(text.toString());
    }

    @Override
    public synchronized void complete() {
      completed = true;
    }
  }
}
