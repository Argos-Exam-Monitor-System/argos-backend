package br.edu.argos.monitoring.ports;

import br.edu.argos.monitoring.api.SessionEvents;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/** Leitura e marcação dos eventos gravados para a dashboard (SPEC-018, seções 7.5 e 7.6). */
public interface EventQueryStore {

  Optional<SessionEvents.Details> find(UUID eventId);

  SessionEvents.Page list(
      Collection<UUID> connectionIds, SessionEvents.Filter filter, int page, int size);

  /**
   * Grava {@code analisado_em} e {@code analisado_por_id} se o evento conta como alerta e ainda não
   * foi marcado. Devolve {@code true} quando esta chamada marcou.
   */
  boolean markReviewed(UUID eventId, UUID reviewerId, Instant reviewedAt);
}
