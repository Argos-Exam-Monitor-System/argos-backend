package br.edu.argos.realtime.usecases;

import br.edu.argos.auth.api.SessionOwnerLookup;
import br.edu.argos.auth.api.SessionResource;
import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.monitoring.api.SessionEvents;
import br.edu.argos.participation.api.EventSourceDirectory;
import br.edu.argos.sessions.api.SessionDirectory;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Dono da sessão de um evento, para a regra de acesso da SPEC-007, seção 7.6 (RN-11, RN-12;
 * CT-093): evento → conexão → sessão → professor → {@code sub} (SPEC-018, seção 7.7, P-01).
 */
@Component
class EventOwners implements SessionOwnerLookup {

  private final SessionEvents events;
  private final EventSourceDirectory sources;
  private final SessionDirectory sessions;
  private final UserDirectory users;

  EventOwners(
      SessionEvents events,
      EventSourceDirectory sources,
      SessionDirectory sessions,
      UserDirectory users) {
    this.events = events;
    this.sources = sources;
    this.sessions = sessions;
    this.users = users;
  }

  @Override
  public SessionResource resource() {
    return SessionResource.EVENT;
  }

  @Override
  public Optional<String> findOwnerSubject(UUID resourceId) {
    return events
        .find(resourceId)
        .flatMap(event -> sources.find(event.connectionId()))
        .flatMap(source -> sessions.findSession(source.sessionId()))
        .flatMap(session -> users.findSubject(session.teacherId()));
  }
}
