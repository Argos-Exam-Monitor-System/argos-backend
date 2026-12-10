package br.edu.argos.sessions.api;

import java.time.Instant;
import java.util.UUID;

/** Criação de sessão na transação de origem, com a identidade usada na reentrega. */
public record SessaoCriada(UUID sessionId, UUID createdBy, Instant createdAt, UUID eventId) {}
