package br.edu.argos.sessions.usecases;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Início da sessão pelo professor (RF-13; CT-016). */
@Service
public class StartSessionUseCase {

  private final SessionTransitions transitions;
  private final SessionDetailsLoader details;

  StartSessionUseCase(SessionTransitions transitions, SessionDetailsLoader details) {
    this.transitions = transitions;
    this.details = details;
  }

  @Transactional
  public SessionDetails execute(UUID id) {
    var now = SessionClock.now();
    return details.load(transitions.apply(id, current -> current.start(now)));
  }
}
