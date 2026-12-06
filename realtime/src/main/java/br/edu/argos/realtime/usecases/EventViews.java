package br.edu.argos.realtime.usecases;

import br.edu.argos.evidence.api.ReportEvidenceReader;
import br.edu.argos.monitoring.api.SessionEvents;
import br.edu.argos.participation.api.EventSourceDirectory;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Monta o {@link EventView} a partir do evento gravado ({@code monitoring :: api}), da participação
 * da conexão ({@code participation :: api}) e do estado da evidência ({@code evidence :: api})
 * (SPEC-018, seção 7.5, Q-10).
 */
@Component
public class EventViews {

  private final SessionEvents events;
  private final EventSourceDirectory sources;
  private final ReportEvidenceReader evidence;

  EventViews(SessionEvents events, EventSourceDirectory sources, ReportEvidenceReader evidence) {
    this.events = events;
    this.sources = sources;
    this.evidence = evidence;
  }

  /** Evento com a participação e a sessão; vazio se o evento ou a conexão não existem. */
  public Optional<Located> find(UUID eventId) {
    return events.find(eventId).flatMap(this::locate);
  }

  Optional<Located> locate(SessionEvents.Details details) {
    return sources
        .find(details.connectionId())
        .map(
            source ->
                new Located(
                    source.sessionId(),
                    of(List.of(details), Map.of(details.connectionId(), source.participationId()))
                        .getFirst()));
  }

  /** Vários eventos, com a participação de cada conexão. */
  List<EventView> of(List<SessionEvents.Details> found, Map<UUID, UUID> participationByConnection) {
    if (found.isEmpty()) {
      return List.of();
    }
    var withEvidence =
        found.stream()
            .filter(details -> details.evidenceId() != null)
            .map(SessionEvents.Details::id)
            .toList();
    var stored =
        withEvidence.isEmpty()
            ? Map.<UUID, ReportEvidenceReader.Details>of()
            : evidence.findReportEvidence(withEvidence);
    return found.stream()
        .map(
            details ->
                view(
                    details,
                    participationByConnection.get(details.connectionId()),
                    stored.get(details.id())))
        .toList();
  }

  private static EventView view(
      SessionEvents.Details details, UUID participationId, ReportEvidenceReader.Details stored) {
    return new EventView(
        details.id(),
        participationId,
        details.connectionId(),
        details.origin() == SessionEvents.Origin.SERVER
            ? EventView.Origin.SERVER
            : EventView.Origin.CLIENT,
        details.sequence(),
        details.type(),
        details.classification() == SessionEvents.Classification.ALERT
            ? EventView.Classification.ALERT
            : EventView.Classification.RECORD,
        details.blacklistItem(),
        details.blacklistVersion(),
        details.dataJson(),
        details.occurredAt(),
        details.receivedAt(),
        details.classificationDivergence(),
        evidence(details, stored),
        details.reviewedAt(),
        details.reviewedBy());
  }

  /** Da {@code evidence :: api} quando existe; senão, o print declarado, pendente (Q-10). */
  private static EventView.Evidence evidence(
      SessionEvents.Details details, ReportEvidenceReader.Details stored) {
    if (stored != null) {
      return new EventView.Evidence(
          stored.id(), EventView.EvidenceStatus.valueOf(stored.status().name()), stored.sha256());
    }
    if (details.evidenceId() == null) {
      return null;
    }
    return new EventView.Evidence(
        details.evidenceId(), EventView.EvidenceStatus.PENDING, details.evidenceSha256());
  }

  /** Evento e a sessão dele. */
  public record Located(UUID sessionId, EventView event) {}
}
