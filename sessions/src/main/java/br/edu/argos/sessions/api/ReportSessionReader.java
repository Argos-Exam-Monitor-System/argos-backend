package br.edu.argos.sessions.api;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Read projection of a session for the reports module. */
public interface ReportSessionReader {
  Optional<Details> findReportSession(UUID sessionId);

  record Details(
      UUID id,
      UUID teacherId,
      String title,
      String classGroup,
      String description,
      Instant createdAt,
      Instant startedAt,
      Instant endedAt,
      Instant deadline,
      SessionClosure closure) {}
}
