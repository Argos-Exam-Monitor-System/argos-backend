package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.ports.SessionStore;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Encerramento automático no horário-limite (RF-15, RN-07; CT-019; SPEC-011, seção 7.5). Finaliza
 * também a sessão criada e nunca iniciada, para liberar o código. Cada sessão é encerrada na
 * própria transação, e a falha de uma não impede as demais.
 */
@Service
public class CloseExpiredSessionsUseCase {

  private static final Logger LOGGER = LoggerFactory.getLogger(CloseExpiredSessionsUseCase.class);

  private final SessionStore sessions;
  private final ExpiredSessionCloser closer;

  CloseExpiredSessionsUseCase(SessionStore sessions, ExpiredSessionCloser closer) {
    this.sessions = sessions;
    this.closer = closer;
  }

  /** Quantidade de sessões encerradas por esta execução. */
  public int execute(Instant now) {
    var closed = 0;
    for (var id : sessions.findExpired(now)) {
      try {
        if (closer.close(id, now)) {
          closed++;
        }
      } catch (RuntimeException exception) {
        LOGGER.error("Falha ao encerrar a sessão {} no horário-limite.", id, exception);
      }
    }
    return closed;
  }
}
