package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read projection of participations and their connection history. */
public interface ReportParticipationReader {
  List<Details> findReportParticipations(UUID sessionId);

  Optional<Details> findReportParticipation(UUID sessionId, UUID participationId);

  enum Status {
    PENDING,
    APPROVED,
    REJECTED,
    ENDED
  }

  record Details(
      UUID id,
      UUID participantId,
      Status status,
      boolean lateEntry,
      Instant endedAt,
      List<ComputerConnection> connections) {}

  record ComputerConnection(
      UUID id, UUID computerId, String hostname, Instant joinedAt, Instant endedAt) {}
}
