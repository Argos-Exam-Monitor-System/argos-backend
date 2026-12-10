package br.edu.argos.reports.messaging;

import br.edu.argos.reports.api.RelatorioSolicitado;
import br.edu.argos.reports.ports.ReportQueue;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Publica o pedido em {@code argos.api} com a chave {@code api.relatorios.gerar} (MQ-006; SPEC-022,
 * seção 7.6, P-03): persistente, {@code mandatory}, {@code message_id} igual ao {@code report_id} e
 * confirmação do broker em até {@code argos.reports.publish-confirm-timeout} (padrão de 5 s). A API
 * não declara exchanges nem filas (INF-I5).
 */
@Component
class RabbitReportQueue implements ReportQueue {

  static final String EXCHANGE = "argos.api";
  static final String ROUTING_KEY = "api.relatorios.gerar";

  private final RabbitTemplate rabbit;
  private final Duration confirmTimeout;

  RabbitReportQueue(
      RabbitTemplate rabbit,
      @Value("${argos.reports.publish-confirm-timeout:PT5S}") Duration confirmTimeout) {
    this.rabbit = rabbit;
    this.confirmTimeout = confirmTimeout;
  }

  @Override
  public void publish(RelatorioSolicitado request) {
    var correlation = new CorrelationData(UUID.randomUUID().toString());
    try {
      rabbit.send(EXCHANGE, ROUTING_KEY, message(request), correlation);
      var confirm = correlation.getFuture().get(confirmTimeout.toMillis(), TimeUnit.MILLISECONDS);
      if (!confirm.ack()) {
        throw new IllegalStateException("O broker recusou o pedido de relatório.");
      }
      if (correlation.getReturned() != null) {
        throw new IllegalStateException("O broker devolveu o pedido de relatório sem rota.");
      }
    } catch (AmqpException | ExecutionException exception) {
      throw new IllegalStateException("Falha ao publicar o pedido de relatório.", exception);
    } catch (TimeoutException exception) {
      throw new IllegalStateException("O broker não confirmou o pedido no prazo.", exception);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Publicação do pedido interrompida.", exception);
    }
  }

  private static Message message(RelatorioSolicitado request) {
    var properties = new MessageProperties();
    properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
    properties.setContentEncoding("UTF-8");
    properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
    properties.setMessageId(request.reportId().toString());
    return new Message(ReportMessages.write(request), properties);
  }
}
