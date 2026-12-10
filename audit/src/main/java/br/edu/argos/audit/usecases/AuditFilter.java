package br.edu.argos.audit.usecases;

import java.time.Instant;
import java.util.UUID;

/** Filtros combinados por AND, com período inclusivo (SPEC-027). */
public record AuditFilter(
    UUID sessionId,
    UUID userId,
    String sessionTitle,
    String userName,
    String action,
    Instant from,
    Instant to) {

  public AuditFilter {
    sessionTitle = normalize(sessionTitle);
    userName = normalize(userName);
  }

  private static String normalize(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }
}
