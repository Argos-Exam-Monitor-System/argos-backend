package br.edu.argos.sessions.usecases;

import java.time.Instant;
import java.util.UUID;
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

  ChangeDeadlineUseCase(SessionTransitions transitions, SessionDetailsLoader details) {
    this.transitions = transitions;
    this.details = details;
  }

  @Transactional
  public SessionDetails execute(UUID id, Instant deadline) {
    var now = SessionClock.now();
    return details.load(transitions.apply(id, current -> current.changeDeadline(deadline, now)));
  }
}
