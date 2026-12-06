package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O heartbeat voltou numa conexão desconectada, que passa de novo a {@code online} (SPEC-014, seção
 * 7.6, Q-04). O módulo {@code monitoring} grava o registro do servidor {@code
 * participant_reconnected}; com {@link ParticipanteDesconectado}, marca o intervalo da interrupção
 * (PT-PD-01, RF-22). O SSE é da T21.
 *
 * @param participantId {@code Usuarios.id} do participante
 */
public record ParticipanteReconectado(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID connectionId,
    Instant reconnectedAt) {

  public ParticipanteReconectado {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(reconnectedAt, "reconnectedAt");
  }
}
