package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.ports.SessionStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Troca do preset antes do início, com uma nova versão da blacklist (PT-PD-08; SPEC-011). */
@Service
public class ChangePresetUseCase {

  private final SessionTransitions transitions;
  private final SessionStore sessions;
  private final BlacklistComposer blacklist;
  private final SessionDetailsLoader details;

  ChangePresetUseCase(
      SessionTransitions transitions,
      SessionStore sessions,
      BlacklistComposer blacklist,
      SessionDetailsLoader details) {
    this.transitions = transitions;
    this.sessions = sessions;
    this.blacklist = blacklist;
    this.details = details;
  }

  @Transactional
  public SessionDetails execute(UUID id, UUID presetId) {
    var now = SessionClock.now();
    var session = transitions.apply(id, current -> current.changePreset(presetId));
    sessions.saveBlacklistVersion(
        blacklist.compose(session.id(), session.blacklistVersion(), presetId, now));
    return details.load(session);
  }
}
