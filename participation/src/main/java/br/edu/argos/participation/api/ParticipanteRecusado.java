package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O professor recusou o pedido de ingresso (RF-21; SPEC-013, seção 7.5). Publicado na transação da
 * recusa, para que a auditoria (T52) guarde a recusa mesmo depois de um novo pedido (PT-PD-09).
 * Também consumido pelo SSE (T21).
 *
 * @param participantId {@code Usuarios.id} do participante
 * @param connectionId conexão do pedido recusado, encerrada na recusa
 * @param rejectedBy {@code Usuarios.id} do professor
 */
public record ParticipanteRecusado(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID connectionId,
    UUID rejectedBy,
    Instant rejectedAt,
    UUID eventId) {

  /** Identidade criada na origem. Eventos legados desserializados podem não ter eventId. */
  public ParticipanteRecusado(
      UUID participationId,
      UUID sessionId,
      UUID participantId,
      UUID connectionId,
      UUID rejectedBy,
      Instant rejectedAt) {
    this(
        participationId,
        sessionId,
        participantId,
        connectionId,
        rejectedBy,
        rejectedAt,
        UUID.randomUUID());
  }

  public ParticipanteRecusado {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(rejectedBy, "rejectedBy");
    Objects.requireNonNull(rejectedAt, "rejectedAt");
  }
}
