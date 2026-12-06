package br.edu.argos.realtime.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.monitoring.api.SessionEvents;
import br.edu.argos.realtime.domain.exceptions.EventNotFoundException;
import br.edu.argos.realtime.domain.exceptions.NotAnAlertException;
import br.edu.argos.realtime.domain.exceptions.UnregisteredUserException;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Marca o alerta como analisado (RF-44; SPEC-018, seção 7.6, Q-04). Só o professor dono chega aqui
 * (matriz da SPEC-007, {@code SESSION_CONDUCT} do recurso evento). Registra quem e quando; o alerta
 * atualizado vai pelo stream ({@code AlertaAnalisado}). A repetição devolve a marcação original.
 */
@Service
public class ReviewAlertUseCase {

  private final UserDirectory users;
  private final SessionEvents events;
  private final EventViews views;

  ReviewAlertUseCase(UserDirectory users, SessionEvents events, EventViews views) {
    this.users = users;
    this.events = events;
    this.views = views;
  }

  public EventView execute(UUID eventId) {
    var reviewer = users.findCurrentUser().orElseThrow(UnregisteredUserException::new);
    var review = events.markReviewed(eventId, reviewer.id());
    return switch (review.outcome()) {
      case NOT_FOUND -> throw new EventNotFoundException();
      case NOT_ALERT -> throw new NotAnAlertException();
      case REVIEWED, ALREADY_REVIEWED ->
          views
              .locate(review.event())
              .map(EventViews.Located::event)
              .orElseThrow(EventNotFoundException::new);
    };
  }
}
