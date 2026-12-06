package br.edu.argos.monitoring.usecases;

import br.edu.argos.monitoring.api.AlertaGerado;
import br.edu.argos.monitoring.api.PrintRegistrado;
import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.ServerEvent;
import java.time.Instant;
import java.util.UUID;

/** Eventos internos do {@code monitoring} (SPEC-015, seção 7.12, Q-09). */
public final class MonitoringAlerts {

  private MonitoringAlerts() {}

  /** Alerta gerado pela API. */
  public static AlertaGerado of(ServerEvent event, UUID sessionId, UUID participationId) {
    return new AlertaGerado(
        event.id(),
        sessionId,
        participationId,
        event.connectionId(),
        AlertaGerado.Origin.SERVER,
        event.type(),
        false,
        null,
        null,
        null,
        event.occurredAt(),
        event.receivedAt());
  }

  /** Evento do cliente que conta como alerta: alerta do cliente ou divergência (P-06). */
  static AlertaGerado of(
      ClientEvent event,
      UUID sessionId,
      UUID participationId,
      boolean divergence,
      String serverBlacklistItem,
      Instant receivedAt) {
    return new AlertaGerado(
        event.id(),
        sessionId,
        participationId,
        event.connectionId(),
        AlertaGerado.Origin.CLIENT,
        event.type(),
        divergence,
        event.blacklistItem(),
        serverBlacklistItem,
        event.evidenceId(),
        event.occurredAt(),
        receivedAt);
  }

  static PrintRegistrado print(ClientEvent event, UUID sessionId, UUID participationId) {
    return new PrintRegistrado(
        event.id(),
        sessionId,
        participationId,
        event.connectionId(),
        event.evidenceId(),
        event.evidenceSha256(),
        event.occurredAt());
  }
}
