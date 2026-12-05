package br.edu.argos.auth.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Dados do token da prova de uma conexão (SPEC-006, seção 7.8; SPEC-014, seção 7.5).
 *
 * @param expiresAt horário-limite vigente mais 10 minutos (PT-PD-02, RN-18)
 */
public record ProofTokenRequest(
    UUID sessionId, UUID participationId, UUID connectionId, Instant issuedAt, Instant expiresAt) {

  public ProofTokenRequest {
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(issuedAt, "issuedAt");
    Objects.requireNonNull(expiresAt, "expiresAt");
    if (!expiresAt.isAfter(issuedAt)) {
      throw new IllegalArgumentException("O token da prova precisa expirar depois da emissão.");
    }
  }
}
