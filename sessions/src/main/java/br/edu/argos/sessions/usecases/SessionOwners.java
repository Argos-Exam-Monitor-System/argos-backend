package br.edu.argos.sessions.usecases;

import br.edu.argos.auth.api.SessionOwnerLookup;
import br.edu.argos.auth.api.SessionResource;
import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.sessions.ports.SessionStore;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Dono da sessão para a regra de acesso da SPEC-007, seção 7.6 (RN-11, RN-12). */
@Component
class SessionOwners implements SessionOwnerLookup {

  private final SessionStore sessions;
  private final UserDirectory users;

  SessionOwners(SessionStore sessions, UserDirectory users) {
    this.sessions = sessions;
    this.users = users;
  }

  @Override
  public SessionResource resource() {
    return SessionResource.SESSION;
  }

  @Override
  public Optional<String> findOwnerSubject(UUID resourceId) {
    return sessions.find(resourceId).flatMap(session -> users.findSubject(session.teacherId()));
  }
}
