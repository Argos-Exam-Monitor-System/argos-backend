package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.api.ParticipanteAprovado;
import br.edu.argos.participation.domain.exceptions.UnregisteredUserException;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aprovação pelo professor dono, inclusive depois do início (RF-21, RN-04, RN-22; CT-027, CT-029).
 * O dono é verificado antes, pela matriz da SPEC-007. Publica {@link ParticipanteAprovado}; o
 * início do monitoramento no cliente é da T15.
 */
@Service
public class ApproveParticipationUseCase {

  private final UserDirectory users;
  private final ParticipationTransitions transitions;
  private final ParticipationDetailsLoader details;
  private final ApplicationEventPublisher events;

  ApproveParticipationUseCase(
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
    var approved =
        transitions.apply(current, participation -> participation.approve(teacher.id(), now));
    var connection = transitions.openConnection(id);
    events.publishEvent(
        new ParticipanteAprovado(
            approved.id(),
            approved.sessionId(),
            approved.participantId(),
            connection.id(),
            approved.lateEntry(),
            teacher.id(),
            now));
    return details.load(approved);
  }
}
