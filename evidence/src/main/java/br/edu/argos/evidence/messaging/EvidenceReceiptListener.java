package br.edu.argos.evidence.messaging;

import br.edu.argos.evidence.domain.InvalidEvidenceReceipt;
import br.edu.argos.evidence.usecases.ReconcileEvidence;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
class EvidenceReceiptListener {

  static final String QUEUE = "api.evidencias.recebidas";
  private static final Logger LOG = LoggerFactory.getLogger(EvidenceReceiptListener.class);
  private final ReconcileEvidence useCase;

  EvidenceReceiptListener(ReconcileEvidence useCase) {
    this.useCase = useCase;
  }

  @RabbitListener(id = "evidence.receipts", queues = QUEUE, ackMode = "MANUAL")
  void onMessage(Message message, Channel channel) {
    Reply reply = Reply.ACK;
    var properties = message.getMessageProperties();
    try {
      var notice = ReceiptMessage.read(message.getBody(), properties.getMessageId());
      useCase.onReceipt(notice.receipt(), notice.sessionId(), notice.participationId());
    } catch (InvalidEvidenceReceipt failure) {
      LOG.warn("Aviso de evidência recusado: {}", failure.getMessage());
      reply = Reply.REJECT;
    } catch (RuntimeException failure) {
      var attempt =
          properties.getHeader("x-delivery-count") instanceof Number count ? count.longValue() : 0;
      LOG.warn(
          "Falha no aviso de evidência na entrega {} ({}).",
          attempt + 1,
          failure.getClass().getSimpleName());
      waitBeforeNack(attempt);
      reply = Reply.REQUEUE;
    }
    try {
      var tag = properties.getDeliveryTag();
      switch (reply) {
        case ACK -> channel.basicAck(tag, false);
        case REJECT -> channel.basicNack(tag, false, false);
        case REQUEUE -> channel.basicNack(tag, false, true);
      }
    } catch (IOException | RuntimeException failure) {
      LOG.warn(
          "Canal do aviso de evidência não respondeu ({}).", failure.getClass().getSimpleName());
    }
  }

  private static void waitBeforeNack(long count) {
    var wait =
        count <= 0 ? Duration.ofSeconds(5) : count == 1 ? Duration.ofSeconds(15) : Duration.ZERO;
    try {
      Thread.sleep(wait);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
  }

  private enum Reply {
    ACK,
    REJECT,
    REQUEUE
  }
}
