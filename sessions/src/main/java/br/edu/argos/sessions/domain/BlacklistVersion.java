package br.edu.argos.sessions.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Cópia versionada da blacklist da sessão (DER rev. 3, {@code VersoesBlacklistSessao}; PT-PD-08).
 *
 * @param content {@code {"version": n, "items": [...]}}, o objeto que a T15 assina (API-Q-07)
 * @param signature {@link #UNSIGNED} até a T15 assinar a versão (SPEC-011, P-01)
 */
public record BlacklistVersion(
    UUID id, UUID sessionId, int version, String content, String signature, Instant createdAt) {

  /** Versão ainda não assinada; o cliente nunca a recebe assim (SPEC-011, P-01). */
  public static final String UNSIGNED = "";

  public BlacklistVersion {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(content, "content");
    Objects.requireNonNull(signature, "signature");
    Objects.requireNonNull(createdAt, "createdAt");
    if (version < 1) {
      throw new IllegalArgumentException("A versão começa em 1.");
    }
  }

  public static BlacklistVersion unsigned(
      UUID sessionId, int version, String content, Instant now) {
    return new BlacklistVersion(UUID.randomUUID(), sessionId, version, content, UNSIGNED, now);
  }
}
