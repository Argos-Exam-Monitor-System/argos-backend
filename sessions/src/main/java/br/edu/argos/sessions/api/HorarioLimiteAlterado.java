package br.edu.argos.sessions.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O professor trocou o horário-limite da sessão (RF-14; SPEC-018, seção 7.8, Q-08). Publicado na
 * transação da troca. Consumidor: SSE {@code sessao} com {@code kind: deadline_changed} (T21).
 *
 * @param deadline novo horário-limite
 */
public record HorarioLimiteAlterado(UUID sessionId, Instant deadline, Instant changedAt) {

  public HorarioLimiteAlterado {
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(deadline, "deadline");
    Objects.requireNonNull(changedAt, "changedAt");
  }
}
