package br.edu.argos.monitoring.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Um evento que não conta como alerta foi gravado (SPEC-018, seção 7.8, Q-08): do cliente, com
 * classificação de registro e sem divergência na reaplicação da blacklist (015-P-06), ou da API
 * ({@code participant_reconnected}, {@code participant_left}, {@code hmac_key_reissued}). Simétrico
 * ao {@link AlertaGerado}. Repetição descartada não publica. Consumidor: SSE {@code evento} (T21).
 *
 * @param type valor do catálogo de {@code type} (API-Q-10)
 */
public record RegistroGravado(
    UUID eventId,
    UUID sessionId,
    UUID participationId,
    UUID connectionId,
    AlertaGerado.Origin origin,
    String type,
    Instant occurredAt,
    Instant receivedAt) {

  public RegistroGravado {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(origin, "origin");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(receivedAt, "receivedAt");
  }
}
