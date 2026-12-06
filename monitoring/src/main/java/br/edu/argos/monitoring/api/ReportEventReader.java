package br.edu.argos.monitoring.api;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Report events for a set of connections already scoped to the requested resource. */
public interface ReportEventReader {
  List<Details> findReportEvents(Collection<UUID> connectionIds, boolean alertsOnly);

  enum Origin {
    CLIENT,
    SERVER
  }

  enum Classification {
    RECORD,
    ALERT
  }

  record Details(
      UUID id,
      UUID connectionId,
      Long sequence,
      Origin origin,
      String type,
      Classification classification,
      String blacklistItem,
      Instant occurredAt,
      Instant receivedAt,
      String dataJson,
      Instant reviewedAt,
      UUID reviewedBy) {}
}
