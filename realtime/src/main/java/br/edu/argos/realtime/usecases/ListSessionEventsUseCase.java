package br.edu.argos.realtime.usecases;

import br.edu.argos.monitoring.api.SessionEvents;
import br.edu.argos.participation.api.ReportParticipationReader;
import br.edu.argos.realtime.domain.exceptions.SessionNotFoundException;
import br.edu.argos.sessions.api.SessionDirectory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Eventos e alertas da sessão, paginados e filtrados (SPEC-018, seção 7.5, P-02 e Q-07). A
 * autorização (dono ou coordenador) é da rota. Participação de outra sessão devolve página vazia.
 */
@Service
public class ListSessionEventsUseCase {

  private final SessionDirectory sessions;
  private final ReportParticipationReader participations;
  private final SessionEvents events;
  private final EventViews views;

  ListSessionEventsUseCase(
      SessionDirectory sessions,
      ReportParticipationReader participations,
      SessionEvents events,
      EventViews views) {
    this.sessions = sessions;
    this.participations = participations;
    this.events = events;
    this.views = views;
  }

  public Result execute(UUID sessionId, Query query) {
    if (sessions.findSession(sessionId).isEmpty()) {
      throw new SessionNotFoundException();
    }
    var participationByConnection = new HashMap<UUID, UUID>();
    for (var participation : participations.findReportParticipations(sessionId)) {
      if (query.participationId() != null && !query.participationId().equals(participation.id())) {
        continue;
      }
      for (var connection : participation.connections()) {
        participationByConnection.put(connection.id(), participation.id());
      }
    }
    var filter =
        new SessionEvents.Filter(
            query.classification() == null
                ? null
                : query.classification() == EventView.Classification.ALERT,
            query.reviewed());
    var page = events.list(participationByConnection.keySet(), filter, query.page(), query.size());
    return new Result(
        views.of(page.items(), participationByConnection),
        query.page(),
        query.size(),
        page.totalItems());
  }

  /**
   * Filtros e página.
   *
   * @param classification {@code ALERT}: os que contam como alerta (015-P-06)
   * @param reviewed só alertas, analisados ou pendentes
   */
  public record Query(
      UUID participationId,
      EventView.Classification classification,
      Boolean reviewed,
      int page,
      int size) {}

  public record Result(List<EventView> items, int page, int size, long totalItems) {

    public Result {
      items = items == null ? null : Collections.unmodifiableList(new ArrayList<>(items));
    }

    public int totalPages() {
      return (int) ((totalItems + size - 1) / size);
    }
  }
}
