package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Retirada pelo professor dono (SPEC-029), publicada na transação do encerramento. */
public record ParticipanteRetirado(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID connectionId,
    UUID removedBy,
    Instant removedAt,
    UUID eventId) {

  public ParticipanteRetirado {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(removedBy, "removedBy");
    Objects.requireNonNull(removedAt, "removedAt");
    Objects.requireNonNull(eventId, "eventId");
  }
}
