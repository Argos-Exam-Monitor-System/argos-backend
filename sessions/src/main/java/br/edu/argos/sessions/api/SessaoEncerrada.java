package br.edu.argos.sessions.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A sessão foi finalizada, pelo professor ou no horário-limite, e a autorização de monitoramento
 * acabou (RN-07; SPEC-011, seção 7.5). Publicado uma vez por sessão, na transação do encerramento,
 * pelo registro de publicações do Spring Modulith.
 *
 * @param endedAt instante do encerramento; no automático, o próprio horário-limite
 */
public record SessaoEncerrada(
    UUID sessionId, SessionClosure closure, Instant endedAt, UUID endedBy, UUID eventId) {

  /** Compatibilidade com consumidores anteriores; autoria ausente em eventos legados. */
  public SessaoEncerrada(UUID sessionId, SessionClosure closure, Instant endedAt) {
    this(sessionId, closure, endedAt, null, UUID.randomUUID());
  }

  public SessaoEncerrada {
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(closure, "closure");
    Objects.requireNonNull(endedAt, "endedAt");
  }
}
