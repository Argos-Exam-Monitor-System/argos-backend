package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.api.SessaoIniciada;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Início da sessão pelo professor (RF-13; CT-016). */
@Service
public class StartSessionUseCase {

  private final SessionTransitions transitions;
  private final SessionDetailsLoader details;
  private final ApplicationEventPublisher events;

  StartSessionUseCase(
      SessionTransitions transitions,
      SessionDetailsLoader details,
      ApplicationEventPublisher events) {
    this.transitions = transitions;
    this.details = details;
    this.events = events;
  }

  @Transactional
  public SessionDetails execute(UUID id) {
    var now = SessionClock.now();
    var session = transitions.apply(id, current -> current.start(now));
    events.publishEvent(new SessaoIniciada(session.id(), session.startedAt(), session.deadline()));
    return details.load(session);
  }
}
