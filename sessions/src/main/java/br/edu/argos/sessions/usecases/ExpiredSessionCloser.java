package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.api.SessaoEncerrada;
import br.edu.argos.sessions.ports.SessionStore;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Encerra uma sessão vencida na própria transação, com bloqueio da linha. */
@Component
class ExpiredSessionCloser {

  private final SessionStore sessions;
  private final ApplicationEventPublisher events;

  ExpiredSessionCloser(SessionStore sessions, ApplicationEventPublisher events) {
    this.sessions = sessions;
    this.events = events;
  }

  /** {@code true} quando esta chamada encerrou a sessão; outra pode tê-la encerrado antes. */
  @Transactional
  public boolean close(UUID id, Instant now) {
    var current = sessions.findForUpdate(id).filter(session -> session.isExpired(now));
    if (current.isEmpty()) {
      return false;
    }
    var ended = current.get().endAtDeadline(now);
    sessions.save(ended);
    events.publishEvent(new SessaoEncerrada(ended.id(), ended.closure(), ended.endedAt()));
    return true;
  }
}
