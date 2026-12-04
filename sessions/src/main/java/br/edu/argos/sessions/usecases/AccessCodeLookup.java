package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.api.SessionAccessCodes;
import br.edu.argos.sessions.domain.AccessCode;
import br.edu.argos.sessions.ports.SessionStore;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Busca da sessão pelo código, aceito até o encerramento (RF-12; CT-014, CT-015). */
@Service
class AccessCodeLookup implements SessionAccessCodes {

  private final SessionStore sessions;

  AccessCodeLookup(SessionStore sessions) {
    this.sessions = sessions;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<UUID> findOpenSessionByCode(String code) {
    if (code == null || AccessCode.normalize(code).isEmpty()) {
      return Optional.empty();
    }
    return sessions.findOpenByCodeHash(AccessCode.hash(code));
  }
}
