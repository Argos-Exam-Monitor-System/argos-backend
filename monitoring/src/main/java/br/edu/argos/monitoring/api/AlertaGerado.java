package br.edu.argos.monitoring.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Um evento que conta como alerta foi gravado (SPEC-015, seção 7.12, Q-09): do cliente, com
 * classificação de alerta ou com divergência na reaplicação da blacklist (P-06), ou da API ({@code
 * event_chain_broken}, {@code client_restarted_offline}, {@code windows_user_mismatch}, {@code
 * participant_disconnected}). Alerta é ocorrência para análise humana, não conclusão de fraude
 * (RN-08). Repetição descartada não publica. Consumidor previsto: SSE da dashboard (T21).
 *
 * @param type valor do catálogo de {@code type} (API-Q-10)
 * @param classificationDivergence a API discordou da classificação do cliente (RF-39)
 * @param blacklistItem item informado pelo cliente; vazio nos eventos da API
 * @param serverBlacklistItem item que a API encontrou ao reaplicar a blacklist; vazio se nenhum
 * @param evidenceId print do alerta (RF-36); vazio enquanto a captura não saiu
 */
public record AlertaGerado(
    UUID eventId,
    UUID sessionId,
    UUID participationId,
    UUID connectionId,
    Origin origin,
    String type,
    boolean classificationDivergence,
    String blacklistItem,
    String serverBlacklistItem,
    UUID evidenceId,
    Instant occurredAt,
    Instant receivedAt) {

  /** Quem gerou o evento (DER rev. 3, {@code tipo_origem_evento}). */
  public enum Origin {
    CLIENT,
    SERVER
  }

  public AlertaGerado {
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
