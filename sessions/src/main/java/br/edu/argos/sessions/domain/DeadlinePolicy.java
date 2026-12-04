package br.edu.argos.sessions.domain;

import br.edu.argos.sessions.domain.exceptions.DeadlineOutOfRangeException;
import java.time.Duration;
import java.time.Instant;

/**
 * O horário-limite fica no futuro e no máximo 4 h depois do início, na criação e na alteração
 * (PT-PD-14). Antes do início, o limite conta a partir de agora (SPEC-011, seção 7.4).
 */
public final class DeadlinePolicy {

  public static final Duration MAX_AFTER_START = Duration.ofHours(4);

  private DeadlinePolicy() {}

  /**
   * @param start início da sessão, ou o instante atual quando ela ainda não começou
   */
  static void require(Instant deadline, Instant start, Instant now) {
    if (!deadline.isAfter(now)) {
      throw new DeadlineOutOfRangeException(DeadlineOutOfRangeException.PAST);
    }
    if (deadline.isAfter(start.plus(MAX_AFTER_START))) {
      throw new DeadlineOutOfRangeException(DeadlineOutOfRangeException.TOO_LATE);
    }
  }
}
