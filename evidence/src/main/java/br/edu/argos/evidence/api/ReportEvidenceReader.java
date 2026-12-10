package br.edu.argos.evidence.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** The persisted evidence metadata, keyed by the event IDs requested by reports. */
public interface ReportEvidenceReader {
  Map<UUID, Details> findReportEvidence(Collection<UUID> eventIds);

  enum Status {
    PENDING,
    RECEIVED,
    RECEIVED_LATE,
    INCONSISTENT,
    NOT_RECEIVED
  }

  record Details(UUID id, String storageKey, String sha256, Status status) {}
}
