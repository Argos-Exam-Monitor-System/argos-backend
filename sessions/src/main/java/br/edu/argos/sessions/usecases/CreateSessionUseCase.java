package br.edu.argos.sessions.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.sessions.api.SessaoCriada;
import br.edu.argos.sessions.domain.AccessCode;
import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.domain.SessionDraft;
import br.edu.argos.sessions.domain.exceptions.UnregisteredUserException;
import br.edu.argos.sessions.ports.SessionStore;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Criação da sessão com código e versão 1 da blacklist (RF-11, RF-12, RN-19; CT-012). */
@Service
public class CreateSessionUseCase {

  private final UserDirectory users;
  private final SessionStore sessions;
  private final AccessCodeIssuer codes;
  private final BlacklistComposer blacklist;
  private final SessionDetailsLoader details;
  private final ApplicationEventPublisher events;

  CreateSessionUseCase(
      UserDirectory users,
      SessionStore sessions,
      AccessCodeIssuer codes,
      BlacklistComposer blacklist,
      SessionDetailsLoader details,
      ApplicationEventPublisher events) {
    this.users = users;
    this.sessions = sessions;
    this.codes = codes;
    this.blacklist = blacklist;
    this.details = details;
    this.events = events;
  }

  @Transactional
  public CreatedSession execute(SessionDraft draft) {
    var now = SessionClock.now();
    var teacher = users.registerCurrentUser().orElseThrow(UnregisteredUserException::new);
    var code = codes.issue();
    var session = Session.create(teacher.id(), draft, AccessCode.hash(code), now);
    var version = blacklist.compose(session.id(), 1, session.presetId(), now);
    sessions.save(session);
    sessions.saveBlacklistVersion(version);
    events.publishEvent(
        new SessaoCriada(session.id(), teacher.id(), session.createdAt(), UUID.randomUUID()));
    return new CreatedSession(details.load(session), code);
  }
}
