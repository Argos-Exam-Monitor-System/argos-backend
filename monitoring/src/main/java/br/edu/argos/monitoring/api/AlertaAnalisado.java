package br.edu.argos.monitoring.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O professor dono marcou um alerta como analisado pela primeira vez (RF-44; SPEC-018, seções 7.6 e
 * 7.8, Q-08). Publicado na transação da marcação; a repetição não publica. Consumidores: SSE {@code
 * alerta} (T21) e auditoria (T52).
 *
 * @param reviewedBy {@code Usuarios.id} de quem marcou
 */
public record AlertaAnalisado(
    UUID eventId,
    UUID sessionId,
    UUID participationId,
    UUID connectionId,
    UUID reviewedBy,
    Instant reviewedAt) {

  public AlertaAnalisado {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(reviewedBy, "reviewedBy");
    Objects.requireNonNull(reviewedAt, "reviewedAt");
  }
}
