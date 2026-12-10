package br.edu.argos.audit.usecases;

import br.edu.argos.audit.persistence.AuditRepository;
import br.edu.argos.audit.persistence.entities.Auditoria;
import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserProfile;
import br.edu.argos.sessions.api.SessionDirectory;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta paginada, sem modificar o histórico. A autorização está na matriz HTTP. */
@Service
public class ListAuditUseCase {
  public record Entry(Auditoria event, UserProfile author, String sessionTitle) {}

  private final AuditRepository store;
  private final SessionDirectory sessions;
  private final UserDirectory users;

  ListAuditUseCase(AuditRepository store, SessionDirectory sessions, UserDirectory users) {
    this.store = store;
    this.sessions = sessions;
    this.users = users;
  }

  @Transactional(readOnly = true)
  public Page<Entry> execute(AuditFilter filter, int page, int size) {
    var sessionIds =
        filter.sessionTitle() == null
            ? null
            : sessions.findIdsByTitle(filter.sessionTitle()).toArray(UUID[]::new);
    var userIds =
        filter.userName() == null
            ? null
            : users.findIdsByName(filter.userName()).toArray(UUID[]::new);
    if ((sessionIds != null && sessionIds.length == 0)
        || (userIds != null && userIds.length == 0)) {
      return Page.empty(PageRequest.of(page, size));
    }
    var result = store.find(filter, sessionIds, userIds, page, size);
    var events = result.getContent();
    var authors =
        users.findProfilesByIds(
            events.stream().map(Auditoria::userId).filter(Objects::nonNull).distinct().toList());
    var titles =
        sessions.findTitlesByIds(
            events.stream()
                .map(ListAuditUseCase::titledSession)
                .filter(Objects::nonNull)
                .distinct()
                .toList());
    return result.map(
        event -> {
          var author = event.userId() == null ? null : authors.get(event.userId());
          var sessionId = titledSession(event);
          return new Entry(event, author, sessionId == null ? null : titles.get(sessionId));
        });
  }

  private static UUID titledSession(Auditoria event) {
    return switch (event.entity()) {
      case "session", "report" -> event.sessionId();
      default -> null;
    };
  }
}
