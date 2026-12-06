package br.edu.argos.realtime.usecases;

import br.edu.argos.auth.api.AuthenticatedUser;
import br.edu.argos.auth.api.CurrentUser;
import br.edu.argos.realtime.domain.exceptions.SessionNotFoundException;
import br.edu.argos.sessions.api.SessionDirectory;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Abertura do stream da sessão (SPEC-018, seção 7.2). A autorização (dono ou coordenador) é da
 * rota; aqui só a existência da sessão, em qualquer estado (Q-03), e o fim do stream no {@code exp}
 * do token (P-03).
 */
@Service
public class OpenStreamUseCase {

  private final SessionDirectory sessions;
  private final CurrentUser currentUser;

  OpenStreamUseCase(SessionDirectory sessions, CurrentUser currentUser) {
    this.sessions = sessions;
    this.currentUser = currentUser;
  }

  /** Instante em que o stream termina; vazio quando o token não tem {@code exp}. */
  public Optional<Instant> execute(UUID sessionId) {
    if (sessions.findSession(sessionId).isEmpty()) {
      throw new SessionNotFoundException();
    }
    return currentUser.get().flatMap(AuthenticatedUser::expiresAtIfPresent);
  }
}
