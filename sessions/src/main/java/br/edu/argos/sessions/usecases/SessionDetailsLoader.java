package br.edu.argos.sessions.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.sessions.domain.Session;
import java.util.List;
import org.springframework.stereotype.Component;

/** Junta às sessões o nome do professor, com uma consulta. */
@Component
class SessionDetailsLoader {

  private final UserDirectory users;

  SessionDetailsLoader(UserDirectory users) {
    this.users = users;
  }

  SessionDetails load(Session session) {
    return loadAll(List.of(session)).getFirst();
  }

  List<SessionDetails> loadAll(List<Session> sessions) {
    var teachers = users.findByIds(sessions.stream().map(Session::teacherId).distinct().toList());
    return sessions.stream()
        .map(
            session ->
                new SessionDetails(
                    session,
                    teachers.getOrDefault(
                        session.teacherId(), new UserSummary(session.teacherId(), ""))))
        .toList();
  }
}
