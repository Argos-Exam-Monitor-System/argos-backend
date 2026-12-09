package br.edu.argos.evidence.domain;

import br.edu.argos.monitoring.api.PrintRegistrado;
import java.time.Instant;
import java.util.UUID;

public record EvidenceReceipt(
    UUID evidenceId,
    String storageKey,
    String sha256,
    int sizeBytes,
    Instant receivedAt,
    UUID connectionId) {

  public static final int MAX_BYTES = 2_000_000;

  public static String key(UUID sessionId, UUID participationId, UUID evidenceId) {
    return "sessoes/%s/%s/%s.jpg".formatted(sessionId, participationId, evidenceId);
  }

  public boolean matches(PrintRegistrado print) {
    return storageKey.equals(key(print.sessionId(), print.participationId(), print.evidenceId()))
        && (connectionId == null || connectionId.equals(print.connectionId()));
  }

  public boolean sameUpload(EvidenceReceipt other) {
    return storageKey.equals(other.storageKey)
        && sha256.equals(other.sha256)
        && sizeBytes == other.sizeBytes
        && receivedAt.equals(other.receivedAt);
  }
}
