package br.edu.argos.audit.usecases;

import java.time.Instant;
import java.util.UUID;

/** Filtros combinados por AND; período inclusivo (SPEC-027). */
public record AuditFilter(
    UUID sessionId,
    UUID userId,
    String sessionTitle,
    String userName,
    String action,
    Instant from,
    Instant to) {

  public AuditFilter {
    sessionTitle = sessionTitle == null || sessionTitle.isBlank() ? null : sessionTitle.strip();
    userName = userName == null || userName.isBlank() ? null : userName.strip();
  }
}
