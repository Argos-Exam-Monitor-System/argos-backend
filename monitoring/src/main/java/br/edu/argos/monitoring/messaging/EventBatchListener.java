package br.edu.argos.monitoring.messaging;

import br.edu.argos.monitoring.domain.EventBatch;
import br.edu.argos.monitoring.messaging.EventBatchMessages.UnreadableMessageException;
import br.edu.argos.monitoring.usecases.ProcessEventBatchUseCase;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Consumidor de {@code api.eventos.processar} (SPEC-015, seção 7.5, Q-04), com ack manual depois do
 * commit. A fila só é conferida (declaração passiva), nunca declarada (INF-I5); com o broker fora,
 * o contêiner tenta de novo sozinho.
 *
 * <p>Na falha, lê {@code x-delivery-count} (ausente vale 0), espera 5 s na primeira e 15 s na
 * segunda, e faz {@code nack} com {@code requeue}; na terceira, o broker manda a mensagem para
 * {@code api.eventos.processar.dlq} (MQ-RT-18, {@code 0412-espera}). A mensagem ilegível não tem
 * como dar certo e vai direto para a DLQ.
 */
@Component
class EventBatchListener {

  static final String ID = "monitoring.event-batches";
  static final String QUEUE = "api.eventos.processar";
  static final String DELIVERY_COUNT = "x-delivery-count";

  private static final Logger LOG = LoggerFactory.getLogger(EventBatchListener.class);

  private final ProcessEventBatchUseCase process;
  private final RetryDelays delays;

  EventBatchListener(
      ProcessEventBatchUseCase process,
      @Value("${argos.monitoring.retry-delays:5s,15s}") String delays) {
    this.process = process;
    this.delays = RetryDelays.parse(delays);
  }

  @RabbitListener(
      id = ID,
      queues = QUEUE,
      ackMode = "MANUAL",
      concurrency = "${argos.monitoring.consumer-concurrency:4}")
  void onMessage(Message message, Channel channel) {
    var tag = message.getMessageProperties().getDeliveryTag();
    EventBatch batch;
    try {
      batch = EventBatchMessages.read(message.getBody());
    } catch (UnreadableMessageException unreadable) {
      LOG.warn("Mensagem ilegível em {}: vai para a DLQ sem novas tentativas.", QUEUE);
      reply(channel, tag, Reply.REJECT);
      return;
    }
    try {
      process.process(batch);
    } catch (RuntimeException failure) {
      var attempt = deliveryCount(message);
      var wait = delays.before(attempt);
      // Só o tipo da exceção: a mensagem de erro do banco pode trazer os dados do evento.
      LOG.warn(
          "Falha ao processar o lote da conexão {} na tentativa {} de 3 ({}); devolvido à fila"
              + " em {} ms.",
          batch.connectionId(),
          attempt + 1,
          failure.getClass().getSimpleName(),
          wait.toMillis());
      sleep(wait);
      reply(channel, tag, Reply.REQUEUE);
      return;
    }
    reply(channel, tag, Reply.ACK);
  }

  private static long deliveryCount(Message message) {
    return message.getMessageProperties().getHeader(DELIVERY_COUNT) instanceof Number count
        ? count.longValue()
        : 0;
  }

  private static void sleep(Duration wait) {
    if (wait.isZero()) {
      return;
    }
    try {
      Thread.sleep(wait);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
  }

  private enum Reply {
    ACK,
    REQUEUE,
    REJECT
  }

  private static void reply(Channel channel, long tag, Reply reply) {
    try {
      switch (reply) {
        case ACK -> channel.basicAck(tag, false);
        case REQUEUE -> channel.basicNack(tag, false, true);
        case REJECT -> channel.basicNack(tag, false, false);
      }
    } catch (IOException | RuntimeException failure) {
      // O canal caiu: o broker devolve a mensagem sozinho, e o consumo é idempotente.
      LOG.warn("Não foi possível responder ao broker ({}).", failure.getClass().getSimpleName());
    }
  }
}
