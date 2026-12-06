package br.edu.argos.monitoring.domain.exceptions;

import java.time.Duration;
import java.util.Objects;

/**
 * O broker não confirmou a publicação do lote: fora do ar, sem confirmação no prazo, {@code nack}
 * ou mensagem devolvida por falta de rota (MQ-007, MQ-010; SPEC-015, seção 7.4). A rota responde
 * 503 com {@code Retry-After}, e o cliente mantém os eventos na fila local.
 */
public final class BrokerUnavailableException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final transient Duration retryAfter;

  public BrokerUnavailableException(String reason, Duration retryAfter, Throwable cause) {
    super(reason, cause);
    this.retryAfter = Objects.requireNonNull(retryAfter, "retryAfter");
  }

  public Duration retryAfter() {
    return retryAfter;
  }
}
