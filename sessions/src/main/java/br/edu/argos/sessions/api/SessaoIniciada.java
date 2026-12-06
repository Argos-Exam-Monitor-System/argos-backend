package br.edu.argos.sessions.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O professor iniciou a sessão (RF-13; SPEC-018, seção 7.8, Q-02 e Q-08). Publicado na transação do
 * início. Consumidor: SSE {@code sessao} com {@code kind: started} (T21).
 *
 * @param deadline horário-limite vigente no início
 */
public record SessaoIniciada(UUID sessionId, Instant startedAt, Instant deadline) {

  public SessaoIniciada {
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(startedAt, "startedAt");
    Objects.requireNonNull(deadline, "deadline");
  }
}
