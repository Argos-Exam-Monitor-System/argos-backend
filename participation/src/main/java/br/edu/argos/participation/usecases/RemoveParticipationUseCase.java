package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.api.ParticipanteRetirado;
import br.edu.argos.participation.domain.exceptions.UnregisteredUserException;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Retirada pelo dono; a autorização HTTP usa SESSION_CONDUCT (SPEC-029). */
@Service
public class RemoveParticipationUseCase {

  private final UserDirectory users;
  private final ParticipationTransitions transitions;
  private final ParticipationDetailsLoader details;
  private final ApplicationEventPublisher events;

  RemoveParticipationUseCase(
      UserDirectory users,
      ParticipationTransitions transitions,
      ParticipationDetailsLoader details,
      ApplicationEventPublisher events) {
    this.users = users;
    this.transitions = transitions;
    this.details = details;
    this.events = events;
  }

  @Transactional
  public ParticipationDetails execute(UUID id) {
    var now = ParticipationClock.now();
    var teacher = users.registerCurrentUser().orElseThrow(UnregisteredUserException::new);
    var current = transitions.load(id);
    var removed = transitions.apply(current, participation -> participation.remove(now));
    var connection = transitions.closeConnections(id, now);
    events.publishEvent(
        new ParticipanteRetirado(
            removed.id(),
            removed.sessionId(),
            removed.participantId(),
            connection.id(),
            teacher.id(),
            now,
            UUID.randomUUID()));
    return details.load(removed);
  }
}
