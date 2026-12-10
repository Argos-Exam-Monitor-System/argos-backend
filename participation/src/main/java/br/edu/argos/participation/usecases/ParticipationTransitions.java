package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.domain.exceptions.ParticipationConflictException;
import br.edu.argos.participation.domain.exceptions.ParticipationNotFoundException;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.api.SessionDirectory;
import java.time.Instant;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Component;

/**
 * Carrega a participação com bloqueio, confere que a sessão não terminou (SPEC-013, Q-09), aplica a
 * transição e grava o resultado.
 */
@Component
class ParticipationTransitions {

  static final String SESSION_FINISHED = "A sessão já está finalizada.";
  static final String NO_OPEN_CONNECTION = "A participação não tem conexão aberta.";

  private final ParticipationStore store;
  private final SessionDirectory sessions;

  ParticipationTransitions(ParticipationStore store, SessionDirectory sessions) {
    this.store = store;
    this.sessions = sessions;
  }

  /** Participação com bloqueio; 404 quando não existe. */
  Participation load(UUID id) {
    return store.findForUpdate(id).orElseThrow(ParticipationNotFoundException::new);
  }

  /** Chamado dentro da transação do caso de uso, depois de {@link #load}. */
  Participation apply(Participation current, UnaryOperator<Participation> transition) {
    requireOpenSession(current);
    var next = transition.apply(current);
    store.save(next);
    return next;
  }

  /** Sessão finalizada: 409 (SPEC-013, Q-09; SPEC-028, seção 7.5). */
  void requireOpenSession(Participation participation) {
    var session =
        sessions
            .findSession(participation.sessionId())
            .orElseThrow(ParticipationNotFoundException::new);
    if (session.isFinished()) {
      throw new ParticipationConflictException(SESSION_FINISHED);
    }
  }

  /**
   * Conexão ativa: a aberta mais antiga, que é a única na participação pendente e a monitorada na
   * aprovada, mesmo com uma conexão aguardando a troca (SPEC-028, seção 7.2, Q-08). Sem conexão
   * aberta, 409: os eventos da transição e o {@code participant_left} precisam de uma conexão, e a
   * exceção desfaz a transição já aplicada.
   */
  Connection openConnection(UUID participationId) {
    var open = store.findOpenConnections(participationId);
    if (open.isEmpty()) {
      throw new ParticipationConflictException(NO_OPEN_CONNECTION);
    }
    return open.getFirst();
  }

  /** Encerra as conexões abertas, inclusive a que aguarda a troca, e devolve a ativa encerrada. */
  Connection closeConnections(UUID participationId, Instant at) {
    var active = openConnection(participationId);
    for (var open : store.findOpenConnections(participationId)) {
      store.saveConnection(open.close(at));
    }
    return active.close(at);
  }
}
