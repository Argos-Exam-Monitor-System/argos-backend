package br.edu.argos.audit.usecases;

import java.time.Instant;
import java.util.UUID;

/** Filtros exatos, combinados por AND; período inclusivo (SPEC-027). */
public record AuditFilter(UUID sessionId, UUID userId, String action, Instant from, Instant to) {}
