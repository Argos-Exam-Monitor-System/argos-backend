package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O professor aprovou o participante, inclusive depois do início (RF-21, RN-22; SPEC-013, seção
 * 7.5). Publicado na transação da aprovação. Consumidores: token da prova e chave HMAC (T15), SSE
 * {@code participante} com {@code kind: approved} (T21) e auditoria (T52).
 *
 * @param participantId {@code Usuarios.id} do participante
 * @param connectionId conexão aberta do pedido aprovado
 * @param lateEntry pedido feito com a sessão em andamento (RN-22)
 * @param approvedBy {@code Usuarios.id} do professor
 */
public record ParticipanteAprovado(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID connectionId,
    boolean lateEntry,
    UUID approvedBy,
    Instant approvedAt,
    UUID eventId) {

  /** Identidade criada na origem. Eventos legados desserializados podem não ter eventId. */
  public ParticipanteAprovado(
      UUID participationId,
      UUID sessionId,
      UUID participantId,
      UUID connectionId,
      boolean lateEntry,
      UUID approvedBy,
      Instant approvedAt) {
    this(
        participationId,
        sessionId,
        participantId,
        connectionId,
        lateEntry,
        approvedBy,
        approvedAt,
        UUID.randomUUID());
  }

  public ParticipanteAprovado {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(approvedBy, "approvedBy");
    Objects.requireNonNull(approvedAt, "approvedAt");
  }
}
