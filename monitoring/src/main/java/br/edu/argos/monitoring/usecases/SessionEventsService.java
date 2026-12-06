package br.edu.argos.monitoring.usecases;

import br.edu.argos.monitoring.api.AlertaAnalisado;
import br.edu.argos.monitoring.api.SessionEvents;
import br.edu.argos.monitoring.ports.EventQueryStore;
import br.edu.argos.participation.api.EventSourceDirectory;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Eventos da sessão para a dashboard (SPEC-018, seções 7.5, 7.6 e 7.8): consulta e marcação de
 * alerta como analisado (RF-44). Só a primeira marcação grava e publica {@link AlertaAnalisado}; a
 * repetição devolve a marcação original (Q-04). A gravação é condicional, então duas marcações
 * simultâneas gravam uma só.
 */
@Service
class SessionEventsService implements SessionEvents {

  private final EventQueryStore store;
  private final EventSourceDirectory sources;
  private final ApplicationEventPublisher events;

  SessionEventsService(
      EventQueryStore store, EventSourceDirectory sources, ApplicationEventPublisher events) {
    this.store = store;
    this.sources = sources;
    this.events = events;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Details> find(UUID eventId) {
    return store.find(eventId);
  }

  @Override
  @Transactional(readOnly = true)
  public Page list(Collection<UUID> connectionIds, Filter filter, int page, int size) {
    return store.list(connectionIds, filter, page, size);
  }

  @Override
  @Transactional
  public Review markReviewed(UUID eventId, UUID reviewerId) {
    var current = store.find(eventId);
    if (current.isEmpty()) {
      return Review.notFound();
    }
    if (!current.get().countsAsAlert()) {
      return new Review(Review.Outcome.NOT_ALERT, current.get());
    }
    var now = MonitoringClock.now();
    if (!store.markReviewed(eventId, reviewerId, now)) {
      return new Review(Review.Outcome.ALREADY_REVIEWED, store.find(eventId).orElseThrow());
    }
    var reviewed = store.find(eventId).orElseThrow();
    var source = sources.find(reviewed.connectionId()).orElseThrow();
    events.publishEvent(
        new AlertaAnalisado(
            reviewed.id(),
            source.sessionId(),
            source.participationId(),
            reviewed.connectionId(),
            reviewerId,
            now));
    return new Review(Review.Outcome.REVIEWED, reviewed);
  }
}
