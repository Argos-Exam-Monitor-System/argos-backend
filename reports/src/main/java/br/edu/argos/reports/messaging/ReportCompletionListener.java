package br.edu.argos.reports.messaging;

import br.edu.argos.reports.domain.ReportCompletion;
import br.edu.argos.reports.domain.exceptions.InvalidCompletionException;
import br.edu.argos.reports.messaging.ReportMessages.UnreadableMessageException;
import br.edu.argos.reports.usecases.ApplyReportCompletionUseCase;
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
 * Consumidor de {@code api.relatorios.concluidos} (MQ-012; SPEC-022, seção 7.7, Q-08), com ack
 * manual depois do commit. A fila só é conferida, nunca declarada (INF-I5).
 *
 * <p>Mensagem repetida ou que levaria o estado para trás: ack sem efeito (API-R-02). Mensagem
 * ilegível, de relatório inexistente, com a chave errada ou com recibo que não confere: direto para
 * a DLQ. Falha transitória: espera 5 s na primeira e 15 s na segunda, e {@code nack} com {@code
 * requeue}; na terceira, o broker manda para {@code api.relatorios.concluidos.dlq} ({@code
 * 0412-espera}, MQ-RT-18).
 */
@Component
class ReportCompletionListener {

  static final String ID = "reports.completions";
  static final String QUEUE = "api.relatorios.concluidos";
  static final String DELIVERY_COUNT = "x-delivery-count";

  private static final Logger LOG = LoggerFactory.getLogger(ReportCompletionListener.class);

  private final ApplyReportCompletionUseCase apply;
  private final RetryDelays delays;

  ReportCompletionListener(
      ApplyReportCompletionUseCase apply,
      @Value("${argos.reports.retry-delays:5s,15s}") String delays) {
    this.apply = apply;
    this.delays = RetryDelays.parse(delays);
  }

  @RabbitListener(
      id = ID,
      queues = QUEUE,
      ackMode = "MANUAL",
      concurrency = "${argos.reports.consumer-concurrency:2}")
  void onMessage(Message message, Channel channel) {
    var tag = message.getMessageProperties().getDeliveryTag();
    ReportCompletion completion;
    try {
      completion =
          ReportMessages.read(
              message.getBody(),
              message.getMessageProperties().getHeader(ReportMessages.RECEIPT_HEADER));
    } catch (UnreadableMessageException unreadable) {
      LOG.warn("Mensagem ilegível em {}: vai para a DLQ sem novas tentativas.", QUEUE);
      reply(channel, tag, Reply.REJECT);
      return;
    }
    try {
      var result = apply.execute(completion);
      LOG.debug(
          "Conclusão {} do relatório {}: {}.", completion.outcome(), completion.reportId(), result);
    } catch (InvalidCompletionException invalid) {
      LOG.warn(
          "Conclusão {} do relatório {} recusada ({}): vai para a DLQ.",
          completion.outcome(),
          completion.reportId(),
          invalid.getMessage());
      reply(channel, tag, Reply.REJECT);
      return;
    } catch (RuntimeException failure) {
      var attempt = deliveryCount(message);
      var wait = delays.before(attempt);
      LOG.warn(
          "Falha ao aplicar a conclusão do relatório {} na tentativa {} de 3 ({}); devolvida à"
              + " fila em {} ms.",
          completion.reportId(),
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
