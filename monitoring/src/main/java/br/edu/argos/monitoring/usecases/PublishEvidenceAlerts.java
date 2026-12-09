package br.edu.argos.monitoring.usecases;

import br.edu.argos.monitoring.api.EvidenceAlerts;
import br.edu.argos.monitoring.api.EvidenceEventDirectory.Scope;
import br.edu.argos.monitoring.api.PrintRegistrado;
import br.edu.argos.monitoring.domain.EventClassification;
import br.edu.argos.monitoring.domain.ServerEvent;
import br.edu.argos.monitoring.ports.ServerEventStore;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class PublishEvidenceAlerts implements EvidenceAlerts {

  private final ServerEventStore store;
  private final ApplicationEventPublisher publisher;

  PublishEvidenceAlerts(ServerEventStore store, ApplicationEventPublisher publisher) {
    this.store = store;
    this.publisher = publisher;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public UUID inconsistent(PrintRegistrado print, Instant detectedAt) {
    var data =
        "{\"evidence_id\":\"%s\",\"event_id\":\"%s\"}"
            .formatted(print.evidenceId(), print.eventId());
    return publish(
        new Scope(print.sessionId(), print.participationId(), print.connectionId()),
        ServerEvent.EVIDENCE_INCONSISTENT,
        data,
        detectedAt);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public UUID eventMissing(Scope origin, UUID evidenceId, Instant detectedAt) {
    return publish(
        origin,
        ServerEvent.EVIDENCE_EVENT_MISSING,
        "{\"evidence_id\":\"%s\"}".formatted(evidenceId),
        detectedAt);
  }

  private UUID publish(Scope origin, String type, String data, Instant detectedAt) {
    var event =
        new ServerEvent(
            UUID.randomUUID(),
            origin.connectionId(),
            type,
            EventClassification.ALERT,
            data,
            detectedAt,
            detectedAt);
    store.save(event);
    publisher.publishEvent(
        MonitoringAlerts.of(event, origin.sessionId(), origin.participationId()));
    return event.id();
  }
}
