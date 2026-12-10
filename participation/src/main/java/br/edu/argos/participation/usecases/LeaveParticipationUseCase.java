package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.api.ParticipanteSaiu;
import br.edu.argos.participation.domain.exceptions.NotParticipationOwnerException;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Saída voluntária pedida pelo cliente do próprio participante (PT-PD-05, 0312-Q9; CT-079). Encerra
 * a participação e a conexão sem alerta de desconexão e publica {@link ParticipanteSaiu}; o módulo
 * {@code monitoring} grava {@code participant_left}. Para voltar, o aluno pede ingresso de novo.
 */
@Service
public class LeaveParticipationUseCase {

  private final UserDirectory users;
  private final ParticipationTransitions transitions;
  private final ParticipationDetailsLoader details;
  private final ApplicationEventPublisher events;

  LeaveParticipationUseCase(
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
    var current = transitions.load(id);
    var participant = users.findCurrentUser().orElseThrow(NotParticipationOwnerException::new);
    if (!current.participantId().equals(participant.id())) {
      throw new NotParticipationOwnerException();
    }
    var left = transitions.apply(current, participation -> participation.leave(now));
    var connection = transitions.closeConnections(id, now);
    events.publishEvent(
        new ParticipanteSaiu(
            left.id(), left.sessionId(), left.participantId(), connection.id(), now));
    return details.load(left);
  }
}
