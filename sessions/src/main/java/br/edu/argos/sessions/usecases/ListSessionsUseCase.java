package br.edu.argos.sessions.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.sessions.domain.SessionStatus;
import br.edu.argos.sessions.ports.SessionStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sessões do usuário do token, inclusive do coordenador (RN-11; SPEC-011, seção 7.2). Quem ainda
 * não foi registrado não tem sessões; a leitura não registra o usuário.
 */
@Service
public class ListSessionsUseCase {

  /** Página de sessões com o professor de cada uma. */
  public record Result(
      List<SessionDetails> items, int page, int size, long totalItems, int totalPages) {

    public Result {
      items = items == null ? null : Collections.unmodifiableList(new ArrayList<>(items));
    }
  }

  private final UserDirectory users;
  private final SessionStore sessions;
  private final SessionDetailsLoader details;

  ListSessionsUseCase(UserDirectory users, SessionStore sessions, SessionDetailsLoader details) {
    this.users = users;
    this.sessions = sessions;
    this.details = details;
  }

  @Transactional(readOnly = true)
  public Result execute(SessionStatus status, int page, int size) {
    var teacher = users.findCurrentUser();
    if (teacher.isEmpty()) {
      return new Result(List.of(), page, size, 0, 0);
    }
    var found = sessions.findByTeacher(teacher.get().id(), status, page, size);
    return new Result(
        details.loadAll(found.items()),
        found.page(),
        found.size(),
        found.totalItems(),
        found.totalPages());
  }
}
