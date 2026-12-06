package br.edu.argos.monitoring.ports;

import br.edu.argos.monitoring.domain.EventBatch;
import br.edu.argos.monitoring.domain.exceptions.BrokerOverloadedException;
import br.edu.argos.monitoring.domain.exceptions.BrokerUnavailableException;

/**
 * Publicação do lote em {@code api.eventos.processar}, com confirmação do broker antes de devolver
 * (MQ-001; SPEC-015, seção 7.4).
 */
public interface EventBatchPublisher {

  /**
   * Publica e espera a confirmação.
   *
   * @throws BrokerOverloadedException se houver lotes demais esperando confirmação
   * @throws BrokerUnavailableException se o broker não confirmar
   */
  void publish(EventBatch batch);
}
