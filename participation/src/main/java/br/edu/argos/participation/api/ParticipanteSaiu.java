package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O participante saiu da sessão antes do fim (PT-PD-05, 0312-Q9; SPEC-013, seção 7.6). Publicado na
 * transação da saída. O módulo {@code monitoring} grava o evento do servidor {@code
 * participant_left}; o SSE {@code participante} com {@code kind: left} é da T21; a auditoria, da
 * T52.
 *
 * @param participantId {@code Usuarios.id} do participante
 * @param connectionId conexão encerrada pela saída
 */
public record ParticipanteSaiu(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID connectionId,
    Instant leftAt,
    UUID eventId) {

  /** Identidade criada na origem. Eventos legados desserializados podem não ter eventId. */
  public ParticipanteSaiu(
      UUID participationId, UUID sessionId, UUID participantId, UUID connectionId, Instant leftAt) {
    this(participationId, sessionId, participantId, connectionId, leftAt, UUID.randomUUID());
  }

  public ParticipanteSaiu {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(leftAt, "leftAt");
  }
}
