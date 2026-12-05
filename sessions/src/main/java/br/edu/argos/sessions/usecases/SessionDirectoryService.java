package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.api.SessionDirectory;
import br.edu.argos.sessions.api.SessionState;
import br.edu.argos.sessions.api.SessionView;
import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.domain.SessionStatus;
import br.edu.argos.sessions.ports.SessionStore;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sessão para os outros módulos (SPEC-013, seção 7.1). */
@Service
class SessionDirectoryService implements SessionDirectory {

  private final SessionStore sessions;

  SessionDirectoryService(SessionStore sessions) {
    this.sessions = sessions;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<SessionView> findSession(UUID sessionId) {
    return sessions.find(sessionId).map(SessionDirectoryService::view);
  }

  private static SessionView view(Session session) {
    return new SessionView(session.id(), session.teacherId(), state(session.status()));
  }

  static SessionState state(SessionStatus status) {
    return switch (status) {
      case CREATED -> SessionState.CREATED;
      case IN_PROGRESS -> SessionState.IN_PROGRESS;
      case FINISHED -> SessionState.FINISHED;
    };
  }
}
