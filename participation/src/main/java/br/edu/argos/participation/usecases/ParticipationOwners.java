package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.SessionOwnerLookup;
import br.edu.argos.auth.api.SessionResource;
import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.api.SessionDirectory;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Dono da sessão da participação, para a regra de acesso da SPEC-007, seção 7.6 (RN-11, RN-12;
 * CT-092).
 */
@Component
class ParticipationOwners implements SessionOwnerLookup {

  private final ParticipationStore store;
  private final SessionDirectory sessions;
  private final UserDirectory users;

  ParticipationOwners(ParticipationStore store, SessionDirectory sessions, UserDirectory users) {
    this.store = store;
    this.sessions = sessions;
    this.users = users;
  }

  @Override
  public SessionResource resource() {
    return SessionResource.PARTICIPATION;
  }

  @Override
  public Optional<String> findOwnerSubject(UUID resourceId) {
    return store
        .find(resourceId)
        .flatMap(participation -> sessions.findSession(participation.sessionId()))
        .flatMap(session -> users.findSubject(session.teacherId()));
  }
}
