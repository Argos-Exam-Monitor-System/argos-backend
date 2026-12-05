package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.api.ParticipanteRecusado;
import br.edu.argos.participation.domain.exceptions.UnregisteredUserException;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recusa pelo professor dono (RF-21, RN-04; CT-028). Encerra a conexão do pedido (SPEC-013, Q-07) e
 * publica {@link ParticipanteRecusado}, que a auditoria guarda mesmo depois de um novo pedido
 * (PT-PD-09).
 */
@Service
public class RejectParticipationUseCase {

  private final UserDirectory users;
  private final ParticipationTransitions transitions;
  private final ParticipationDetailsLoader details;
  private final ApplicationEventPublisher events;

  RejectParticipationUseCase(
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
    var rejected =
        transitions.apply(current, participation -> participation.reject(teacher.id(), now));
    var connection = transitions.closeConnections(id, now);
    events.publishEvent(
        new ParticipanteRecusado(
            rejected.id(),
            rejected.sessionId(),
            rejected.participantId(),
            connection.id(),
            teacher.id(),
            now));
    return details.load(rejected);
  }
}
