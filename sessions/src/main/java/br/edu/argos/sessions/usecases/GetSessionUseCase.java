package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.domain.exceptions.SessionNotFoundException;
import br.edu.argos.sessions.ports.SessionStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta da sessão pelo dono ou pelo coordenador (RN-11); o acesso é da SPEC-007. */
@Service
public class GetSessionUseCase {

  private final SessionStore sessions;
  private final SessionDetailsLoader details;

  GetSessionUseCase(SessionStore sessions, SessionDetailsLoader details) {
    this.sessions = sessions;
    this.details = details;
  }

  @Transactional(readOnly = true)
  public SessionDetails execute(UUID id) {
    return details.load(sessions.find(id).orElseThrow(SessionNotFoundException::new));
  }
}
