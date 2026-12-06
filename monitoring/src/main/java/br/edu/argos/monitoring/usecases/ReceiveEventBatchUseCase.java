package br.edu.argos.monitoring.usecases;

import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.EventBatch;
import br.edu.argos.monitoring.domain.OccurrenceWindow;
import br.edu.argos.monitoring.domain.exceptions.OccurrenceOutsideWindowException;
import br.edu.argos.monitoring.ports.EventBatchPublisher;
import br.edu.argos.participation.api.EventSourceAuthorization;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Recepção do lote de eventos (RF-37, RNF-19, RNF-20; SPEC-015, seções 7.2 a 7.4): autoriza pelo
 * dono da conexão e pela participação aprovada, confere a janela de ocorrência e publica em {@code
 * api.eventos.processar}, esperando a confirmação do broker. Qualquer recusa acontece antes da
 * publicação, e nada é publicado.
 */
@Service
public class ReceiveEventBatchUseCase {

  private final EventSourceAuthorization authorization;
  private final EventBatchPublisher publisher;
  private final Duration clockTolerance;

  ReceiveEventBatchUseCase(
      EventSourceAuthorization authorization,
      EventBatchPublisher publisher,
      @Value("${argos.monitoring.clock-tolerance:PT5S}") Duration clockTolerance) {
    this.authorization = authorization;
    this.publisher = publisher;
    this.clockTolerance = clockTolerance;
  }

  /**
   * @throws br.edu.argos.participation.api.EventSourceRejected se a participação recusar o envio
   * @throws OccurrenceOutsideWindowException se algum evento ocorreu fora da janela (RNF-24)
   * @throws br.edu.argos.monitoring.domain.exceptions.BrokerOverloadedException em sobrecarga
   * @throws br.edu.argos.monitoring.domain.exceptions.BrokerUnavailableException sem confirmação
   */
  public BatchReceipt execute(UUID connectionId, List<ClientEvent> events) {
    var source = authorization.authorize(connectionId);
    var receivedAt = MonitoringClock.now();
    var window =
        OccurrenceWindow.of(
            source.sessionStartedAt(), source.connectionEndedAt(), receivedAt, clockTolerance);
    var outside = new ArrayList<Integer>();
    for (var index = 0; index < events.size(); index++) {
      if (!window.contains(events.get(index).occurredAt())) {
        outside.add(index);
      }
    }
    if (!outside.isEmpty()) {
      throw new OccurrenceOutsideWindowException(outside);
    }
    publisher.publish(new EventBatch(connectionId, receivedAt, events));
    return new BatchReceipt(events.size(), receivedAt);
  }
}
