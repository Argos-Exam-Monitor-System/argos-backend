package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.domain.AccessCode;
import br.edu.argos.sessions.domain.exceptions.AccessCodeUnavailableException;
import br.edu.argos.sessions.ports.SessionStore;
import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Gera um código que nenhuma sessão não finalizada usa (PT-PD-18; SPEC-011, seção 7.3). O índice
 * único parcial do banco continua sendo a garantia final.
 */
@Component
class AccessCodeIssuer {

  static final int ATTEMPTS = 5;

  private final SessionStore sessions;
  private final SecureRandom random = new SecureRandom();

  AccessCodeIssuer(SessionStore sessions) {
    this.sessions = sessions;
  }

  /** Código em texto; o hash sai de {@link AccessCode#hash(String)}. */
  String issue() {
    for (var attempt = 0; attempt < ATTEMPTS; attempt++) {
      var code = AccessCode.generate(random);
      if (!sessions.isCodeInUse(AccessCode.hash(code))) {
        return code;
      }
    }
    throw new AccessCodeUnavailableException();
  }
}
