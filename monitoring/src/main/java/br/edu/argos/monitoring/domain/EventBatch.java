package br.edu.argos.monitoring.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Lote aceito na rota e publicado em {@code api.eventos.processar} (SPEC-015, seção 7.4; {@code
 * docs/contracts/messaging.md}).
 *
 * @param receivedAt horário de recebimento na API; vira o {@code recebido_em} dos eventos (RNF-08)
 */
public record EventBatch(UUID connectionId, Instant receivedAt, List<ClientEvent> events) {

  public EventBatch {
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(receivedAt, "receivedAt");
    events = List.copyOf(events);
    if (events.isEmpty()) {
      throw new IllegalArgumentException("O lote precisa de pelo menos um evento.");
    }
  }
}
