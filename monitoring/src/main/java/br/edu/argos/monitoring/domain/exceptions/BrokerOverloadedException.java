package br.edu.argos.monitoring.domain.exceptions;

import java.time.Duration;
import java.util.Objects;

/**
 * Lotes demais esperando a confirmação do broker (SPEC-015, seção 7.4, Q-03): a rota responde 429
 * com {@code Retry-After}, sem publicar.
 */
public final class BrokerOverloadedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final transient Duration retryAfter;

  public BrokerOverloadedException(Duration retryAfter) {
    super("Lotes demais esperando a confirmação do broker.");
    this.retryAfter = Objects.requireNonNull(retryAfter, "retryAfter");
  }

  public Duration retryAfter() {
    return retryAfter;
  }
}
