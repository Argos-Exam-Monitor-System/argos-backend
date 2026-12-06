package br.edu.argos.sessions.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.sessions.api.SessaoEncerrada;
import br.edu.argos.sessions.domain.exceptions.UnregisteredUserException;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Encerramento pelo professor (RF-15; CT-018). A finalização encerra a autorização de monitoramento
 * (RN-07) e publica {@link SessaoEncerrada}.
 */
@Service
public class EndSessionUseCase {

  private final UserDirectory users;
  private final SessionTransitions transitions;
  private final SessionDetailsLoader details;
  private final ApplicationEventPublisher events;

  EndSessionUseCase(
      UserDirectory users,
      SessionTransitions transitions,
      SessionDetailsLoader details,
      ApplicationEventPublisher events) {
    this.users = users;
    this.transitions = transitions;
    this.details = details;
    this.events = events;
  }

  @Transactional
  public SessionDetails execute(UUID id) {
    var now = SessionClock.now();
    var author = users.registerCurrentUser().orElseThrow(UnregisteredUserException::new);
    var session = transitions.apply(id, current -> current.endByTeacher(now));
    events.publishEvent(
        new SessaoEncerrada(
            session.id(), session.closure(), session.endedAt(), author.id(), UUID.randomUUID()));
    return details.load(session);
  }
}
