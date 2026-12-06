package br.edu.argos.monitoring.messaging;

import br.edu.argos.monitoring.domain.EventBatch;
import br.edu.argos.monitoring.domain.exceptions.BrokerOverloadedException;
import br.edu.argos.monitoring.domain.exceptions.BrokerUnavailableException;
import br.edu.argos.monitoring.ports.EventBatchPublisher;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Publica o lote em {@code argos.api} com a chave {@code api.eventos.processar} e espera a
 * confirmação do broker (MQ-001; SPEC-015, seção 7.4, Q-03). A mensagem é persistente e {@code
 * mandatory}: sem rota, volta e conta como falha. A API não declara exchanges nem filas (INF-I5).
 *
 * <p>Até {@code argos.monitoring.max-in-flight-batches} lotes (padrão 32) esperam confirmação ao
 * mesmo tempo; acima disso, 429. Sem confirmação em {@code
 * argos.monitoring.publish-confirm-timeout} (padrão de 5 s), {@code nack}, devolução ou falha de
 * conexão: 503.
 */
@Component
class RabbitEventBatchPublisher implements EventBatchPublisher {

  static final String EXCHANGE = "argos.api";
  static final String ROUTING_KEY = "api.eventos.processar";

  private static final Logger LOG = LoggerFactory.getLogger(RabbitEventBatchPublisher.class);

  private final RabbitTemplate rabbit;
  private final Semaphore inFlight;
  private final Duration confirmTimeout;
  private final Duration unavailableRetryAfter;
  private final Duration overloadRetryAfter;

  RabbitEventBatchPublisher(
      RabbitTemplate rabbit,
      @Value("${argos.monitoring.max-in-flight-batches:32}") int maxInFlight,
      @Value("${argos.monitoring.publish-confirm-timeout:PT5S}") Duration confirmTimeout,
      @Value("${argos.monitoring.unavailable-retry-after:PT10S}") Duration unavailableRetryAfter,
      @Value("${argos.monitoring.overload-retry-after:PT5S}") Duration overloadRetryAfter) {
    this.rabbit = rabbit;
    this.inFlight = new Semaphore(maxInFlight);
    this.confirmTimeout = confirmTimeout;
    this.unavailableRetryAfter = unavailableRetryAfter;
    this.overloadRetryAfter = overloadRetryAfter;
  }

  @Override
  public void publish(EventBatch batch) {
    if (!inFlight.tryAcquire()) {
      throw new BrokerOverloadedException(overloadRetryAfter);
    }
    try {
      var correlation = new CorrelationData(UUID.randomUUID().toString());
      rabbit.send(EXCHANGE, ROUTING_KEY, message(batch), correlation);
      var confirm = correlation.getFuture().get(confirmTimeout.toMillis(), TimeUnit.MILLISECONDS);
      if (!confirm.ack()) {
        throw unavailable("O broker recusou a publicação.", null);
      }
      if (correlation.getReturned() != null) {
        throw unavailable("O broker devolveu a mensagem sem rota.", null);
      }
    } catch (AmqpException | ExecutionException exception) {
      throw unavailable("Falha ao publicar no broker.", exception);
    } catch (TimeoutException exception) {
      throw unavailable("O broker não confirmou a publicação no prazo.", exception);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw unavailable("Publicação interrompida.", exception);
    } finally {
      inFlight.release();
    }
  }

  private BrokerUnavailableException unavailable(String reason, Throwable cause) {
    LOG.warn("Lote não publicado em {}: {}", ROUTING_KEY, reason);
    return new BrokerUnavailableException(reason, unavailableRetryAfter, cause);
  }

  private static Message message(EventBatch batch) {
    var properties = new MessageProperties();
    properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
    properties.setContentEncoding("UTF-8");
    properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
    properties.setMessageId(batch.events().getFirst().id().toString());
    return new Message(EventBatchMessages.write(batch), properties);
  }
}
