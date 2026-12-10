package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.api.ReportSessionReader;
import br.edu.argos.sessions.api.SessionDirectory;
import br.edu.argos.sessions.api.SessionState;
import br.edu.argos.sessions.api.SessionView;
import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.domain.SessionStatus;
import br.edu.argos.sessions.ports.SessionStore;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sessão para os outros módulos (SPEC-013, seção 7.1). */
@Service
class SessionDirectoryService implements SessionDirectory, ReportSessionReader {

  private final SessionStore sessions;

  SessionDirectoryService(SessionStore sessions) {
    this.sessions = sessions;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<SessionView> findSession(UUID sessionId) {
    return sessions.find(sessionId).map(SessionDirectoryService::view);
  }

  @Override
  @Transactional(readOnly = true)
  public List<UUID> findIdsByTitle(String title) {
    return sessions.findIdsByTitle(title);
  }

  @Override
  @Transactional(readOnly = true)
  public Map<UUID, String> findTitlesByIds(Collection<UUID> ids) {
    return sessions.findTitlesByIds(ids);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Details> findReportSession(UUID sessionId) {
    return sessions
        .find(sessionId)
        .map(
            session ->
                new Details(
                    session.id(),
                    session.teacherId(),
                    session.title(),
                    session.classGroup(),
                    session.description(),
                    session.createdAt(),
                    session.startedAt(),
                    session.endedAt(),
                    session.deadline(),
                    session.closure()));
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
