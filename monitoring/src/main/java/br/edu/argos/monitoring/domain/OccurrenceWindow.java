package br.edu.argos.monitoring.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Janela em que um evento pode ter ocorrido (RNF-24; SPEC-015, seção 7.3, Q-02): do início da
 * sessão ao fim da conexão, sem passar do horário de recebimento, com uma tolerância para o relógio
 * do cliente, que calcula {@code occurred_at} a partir do {@code server_time} (RNF-08). Evento
 * ocorrido antes do fim e enviado depois cabe na janela (CT-095).
 */
public record OccurrenceWindow(Instant earliest, Instant latest) {

  public OccurrenceWindow {
    Objects.requireNonNull(earliest, "earliest");
    Objects.requireNonNull(latest, "latest");
  }

  /**
   * @param sessionStartedAt início da sessão
   * @param connectionEndedAt fim da conexão, ou vazio se aberta
   * @param receivedAt horário de recebimento na API
   */
  public static OccurrenceWindow of(
      Instant sessionStartedAt, Instant connectionEndedAt, Instant receivedAt, Duration tolerance) {
    Objects.requireNonNull(sessionStartedAt, "sessionStartedAt");
    Objects.requireNonNull(receivedAt, "receivedAt");
    var latest = receivedAt.plus(tolerance);
    if (connectionEndedAt != null && connectionEndedAt.isBefore(latest)) {
      latest = connectionEndedAt;
    }
    return new OccurrenceWindow(sessionStartedAt.minus(tolerance), latest);
  }

  public boolean contains(Instant occurredAt) {
    return !occurredAt.isBefore(earliest) && !occurredAt.isAfter(latest);
  }
}
