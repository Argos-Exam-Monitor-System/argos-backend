package br.edu.argos.monitoring.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.EventBatch;
import br.edu.argos.monitoring.domain.EventClassification;
import br.edu.argos.monitoring.domain.exceptions.BrokerOverloadedException;
import br.edu.argos.monitoring.domain.exceptions.BrokerUnavailableException;
import java.net.ConnectException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * Publicação com confirmação e limite de lotes em voo (MQ-001, MQ-007, MQ-010; SPEC-015, seção 7.4,
 * Q-03). O broker real é exercitado em {@code EventBatchApiIntegrationTest} e {@code
 * EventBrokerOutageIntegrationTest}.
 */
class RabbitEventBatchPublisherTest {

  private static final UUID CONNECTION = UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f");
  private static final UUID FIRST_EVENT = UUID.fromString("1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d");

  private final RabbitTemplate rabbit = mock(RabbitTemplate.class);

  @Test
  void publishesAPersistentJsonMessageAndReturnsAfterTheConfirmation() {
    var sent = new CompletableFuture<Message>();
    answer(
        (message, correlation) -> {
          sent.complete(message);
          correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
        });

    publisher(4, Duration.ofSeconds(1)).publish(batch());

    var properties = sent.join().getMessageProperties();
    assertThat(properties.getContentType()).isEqualTo("application/json");
    assertThat(properties.getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
    assertThat(properties.getMessageId()).isEqualTo(FIRST_EVENT.toString());
  }

  @Test
  void nackReturnTimeoutAndConnectionFailureAreUnavailableWithRetryAfter() {
    answer(
        (message, correlation) ->
            correlation.getFuture().complete(new CorrelationData.Confirm(false, "nack")));
    assertUnavailable(publisher(4, Duration.ofSeconds(1)));

    answer(
        (message, correlation) -> {
          correlation.setReturned(
              new ReturnedMessage(message, 312, "NO_ROUTE", "argos.api", "api.eventos.processar"));
          correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
        });
    assertUnavailable(publisher(4, Duration.ofSeconds(1)));

    answer((message, correlation) -> {});
    assertUnavailable(publisher(4, Duration.ofMillis(100)));

    doThrow(new AmqpConnectException(new ConnectException("recusada")))
        .when(rabbit)
        .send(eq("argos.api"), eq("api.eventos.processar"), any(Message.class), any());
    assertUnavailable(publisher(4, Duration.ofSeconds(1)));
  }

  @Test
  void refusesAboveTheBatchesInFlightAndReleasesThePermit() throws Exception {
    var waiting = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    answer(
        (message, correlation) -> {
          waiting.countDown();
          Thread.ofVirtual()
              .start(
                  () -> {
                    await(release);
                    correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
                  });
        });
    var publisher = publisher(1, Duration.ofSeconds(5));
    var first = CompletableFuture.runAsync(() -> publisher.publish(batch()));
    assertThat(waiting.await(5, TimeUnit.SECONDS)).isTrue();

    assertThatThrownBy(() -> publisher.publish(batch()))
        .isInstanceOfSatisfying(
            BrokerOverloadedException.class,
            overloaded -> assertThat(overloaded.retryAfter()).isEqualTo(Duration.ofSeconds(5)));

    release.countDown();
    first.get(5, TimeUnit.SECONDS);
    publisher.publish(batch());
  }

  private void assertUnavailable(RabbitEventBatchPublisher publisher) {
    assertThatThrownBy(() -> publisher.publish(batch()))
        .isInstanceOfSatisfying(
            BrokerUnavailableException.class,
            unavailable -> assertThat(unavailable.retryAfter()).isEqualTo(Duration.ofSeconds(10)));
  }

  private void answer(BiConsumer<Message, CorrelationData> broker) {
    doAnswer(
            invocation -> {
              broker.accept(invocation.getArgument(2), invocation.getArgument(3));
              return null;
            })
        .when(rabbit)
        .send(eq("argos.api"), eq("api.eventos.processar"), any(Message.class), any());
  }

  private RabbitEventBatchPublisher publisher(int maxInFlight, Duration confirmTimeout) {
    return new RabbitEventBatchPublisher(
        rabbit, maxInFlight, confirmTimeout, Duration.ofSeconds(10), Duration.ofSeconds(5));
  }

  private static EventBatch batch() {
    return new EventBatch(
        CONNECTION,
        Instant.parse("2026-12-03T13:05:05Z"),
        List.of(
            new ClientEvent(
                FIRST_EVENT,
                CONNECTION,
                1,
                Instant.parse("2026-12-03T13:05:03Z"),
                "window_focus_changed",
                EventClassification.RECORD,
                null,
                1,
                Map.of(),
                null,
                null,
                null)));
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
  }
}
