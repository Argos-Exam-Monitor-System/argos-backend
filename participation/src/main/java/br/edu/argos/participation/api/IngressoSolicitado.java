package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O participante pediu ingresso e a participação está pendente (RF-18; SPEC-013, seção 7.1).
 * Publicado na transação do pedido. Consumidores: SSE {@code participante} com {@code kind:
 * requested} (T21) e auditoria (T52).
 *
 * @param participantId {@code Usuarios.id} do participante
 * @param windowsUserMismatch usuário do Windows diferente da matrícula do SUAP (RN-05A)
 * @param lateEntry pedido feito com a sessão em andamento (RN-22)
 * @param reopened a participação voltou a pendente depois de recusa ou saída (PT-PD-09, PT-PD-05)
 */
public record IngressoSolicitado(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID connectionId,
    UUID computerId,
    boolean windowsUserMismatch,
    boolean lateEntry,
    boolean reopened,
    Instant requestedAt,
    UUID eventId) {

  /** Identidade criada na origem. Eventos legados desserializados podem não ter eventId. */
  public IngressoSolicitado(
      UUID participationId,
      UUID sessionId,
      UUID participantId,
      UUID connectionId,
      UUID computerId,
      boolean windowsUserMismatch,
      boolean lateEntry,
      boolean reopened,
      Instant requestedAt) {
    this(
        participationId,
        sessionId,
        participantId,
        connectionId,
        computerId,
        windowsUserMismatch,
        lateEntry,
        reopened,
        requestedAt,
        UUID.randomUUID());
  }

  public IngressoSolicitado {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(computerId, "computerId");
    Objects.requireNonNull(requestedAt, "requestedAt");
  }
}
