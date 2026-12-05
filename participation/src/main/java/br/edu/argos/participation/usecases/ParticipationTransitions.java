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
    var session =
        sessions.findSession(current.sessionId()).orElseThrow(ParticipationNotFoundException::new);
    if (session.isFinished()) {
      throw new ParticipationConflictException(SESSION_FINISHED);
    }
    var next = transition.apply(current);
    store.save(next);
    return next;
  }

  /**
   * Conexão aberta do pedido; a última quando houver mais de uma. Sem conexão aberta (encerrada
   * pela T15 ou pela T54), 409: os eventos da transição e o {@code participant_left} precisam de
   * uma conexão, e a exceção desfaz a transição já aplicada.
   */
  Connection openConnection(UUID participationId) {
    var open = store.findOpenConnections(participationId);
    if (open.isEmpty()) {
      throw new ParticipationConflictException(NO_OPEN_CONNECTION);
    }
    return open.getLast();
  }

  /** Encerra as conexões abertas e devolve a última encerrada. */
  Connection closeConnections(UUID participationId, Instant at) {
    var last = openConnection(participationId);
    for (var open : store.findOpenConnections(participationId)) {
      store.saveConnection(open.close(at));
    }
    return last.close(at);
  }
}
