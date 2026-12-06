package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.api.TrocaDeComputadorAutorizada;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.OpenConnections;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.domain.exceptions.ParticipationConflictException;
import br.edu.argos.participation.domain.exceptions.ParticipationNotFoundException;
import br.edu.argos.participation.domain.exceptions.UnregisteredUserException;
import br.edu.argos.participation.ports.ParticipationStore;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Autorização da troca de computador pelo professor dono (API-Q-04, RF-23, RN-22; CT-032; SPEC-028,
 * seção 7.5). A conexão que aguardava passa a ser a ativa, a antiga é encerrada sem alerta, e o
 * módulo {@code monitoring} grava {@code computer_switch_authorized}. O dono é verificado antes,
 * pela matriz da SPEC-007.
 */
@Service
public class AuthorizeConnectionUseCase {

  static final String NOT_APPROVED = "A participação não está aprovada.";
  static final String NOT_AWAITING = "A conexão não aguarda autorização.";

  private final UserDirectory users;
  private final ParticipationTransitions transitions;
  private final ParticipationStore store;
  private final ApplicationEventPublisher events;

  AuthorizeConnectionUseCase(
      UserDirectory users,
      ParticipationTransitions transitions,
      ParticipationStore store,
      ApplicationEventPublisher events) {
    this.users = users;
    this.transitions = transitions;
    this.store = store;
    this.events = events;
  }

  @Transactional
  public ConnectionDetails execute(UUID participationId, UUID connectionId) {
    var now = ParticipationClock.now();
    var teacher = users.registerCurrentUser().orElseThrow(UnregisteredUserException::new);
    var participation = transitions.load(participationId);
    var requested =
        store
            .findConnection(connectionId)
            .filter(connection -> connection.participationId().equals(participationId))
            .orElseThrow(ParticipationNotFoundException::new);
    transitions.requireOpenSession(participation);
    if (participation.status() != ParticipationStatus.APPROVED) {
      throw new ParticipationConflictException(NOT_APPROVED);
    }
    var open = OpenConnections.of(participation, store.findOpenConnections(participationId));
    if (!open.isAwaiting(requested.id())) {
      throw new ParticipationConflictException(NOT_AWAITING);
    }

    // Bloqueio das duas conexões na ordem de ingresso, para não cruzar com o heartbeat (Q-06).
    var previous = lock(open.active().orElseThrow().id());
    var authorized = lock(requested.id()).authorizeSwap(teacher.id());
    store.saveConnection(previous.close(now));
    store.saveConnection(authorized);

    events.publishEvent(
        new TrocaDeComputadorAutorizada(
            participation.id(),
            participation.sessionId(),
            participation.participantId(),
            previous.id(),
            authorized.id(),
            teacher.id(),
            now));
    var computer = store.findComputers(List.of(authorized.computerId()));
    return new ConnectionDetails(authorized, computer.get(authorized.computerId()), false);
  }

  private Connection lock(UUID connectionId) {
    return store
        .findConnectionForUpdate(connectionId)
        .orElseThrow(() -> new IllegalStateException("Conexão inexistente."));
  }
}
