package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.api.HorarioLimiteAlterado;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Novo horário-limite, no máximo 4 h depois do início (RF-14; PT-PD-14). A chegada ao cliente é da
 * T15.
 */
@Service
public class ChangeDeadlineUseCase {

  private final SessionTransitions transitions;
  private final SessionDetailsLoader details;
  private final ApplicationEventPublisher events;

  ChangeDeadlineUseCase(
      SessionTransitions transitions,
      SessionDetailsLoader details,
      ApplicationEventPublisher events) {
    this.transitions = transitions;
    this.details = details;
    this.events = events;
  }

  @Transactional
  public SessionDetails execute(UUID id, Instant deadline) {
    var now = SessionClock.now();
    var session = transitions.apply(id, current -> current.changeDeadline(deadline, now));
    events.publishEvent(new HorarioLimiteAlterado(session.id(), session.deadline(), now));
    return details.load(session);
  }
}
