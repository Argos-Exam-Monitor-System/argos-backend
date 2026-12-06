package br.edu.argos.sessions.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O professor gerou outro código de ingresso, e o anterior deixou de valer (RF-12; SPEC-018, seção
 * 7.8, Q-08). Publicado na transação da troca. Não leva o código nem o hash (API-Q-12). Consumidor:
 * SSE {@code sessao} com {@code kind: code_changed} (T21).
 */
public record CodigoRegenerado(UUID sessionId, Instant generatedAt) {

  public CodigoRegenerado {
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(generatedAt, "generatedAt");
  }
}
