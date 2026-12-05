package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.ParticipationStatus;
import java.util.UUID;

/** Participação criada ou reaberta e a conexão deste computador. */
public record EnrollmentResult(
    UUID participationId, UUID connectionId, ParticipationStatus status) {}
