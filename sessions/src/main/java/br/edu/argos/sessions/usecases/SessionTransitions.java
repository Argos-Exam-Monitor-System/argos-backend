package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.domain.exceptions.SessionNotFoundException;
import br.edu.argos.sessions.ports.SessionStore;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Component;

/** Carrega a sessão com bloqueio, aplica a transição e grava o resultado. */
@Component
class SessionTransitions {

  private final SessionStore sessions;

  SessionTransitions(SessionStore sessions) {
    this.sessions = sessions;
  }

  /** Chamado dentro da transação do caso de uso. */
  Session apply(UUID id, UnaryOperator<Session> transition) {
    var current = sessions.findForUpdate(id).orElseThrow(SessionNotFoundException::new);
    var next = transition.apply(current);
    sessions.save(next);
    return next;
  }
}
