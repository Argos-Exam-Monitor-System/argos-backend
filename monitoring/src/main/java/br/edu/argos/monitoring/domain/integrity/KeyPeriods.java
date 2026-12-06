package br.edu.argos.monitoring.domain.integrity;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Períodos de chave HMAC de uma conexão (SPEC-015, seção 7.8, P-01): a chave de um evento de
 * sequência {@code s} é a da entrega com o maior {@code from_sequence ≤ s}; em empate, a mais
 * recente (o cliente pediu a chave de novo antes de assinar).
 */
public final class KeyPeriods {

  private static final Comparator<KeyDelivery> NEWEST_PERIOD_FIRST =
      Comparator.comparingLong(KeyDelivery::fromSequence)
          .thenComparing(KeyDelivery::deliveredAt)
          .reversed();

  private final List<KeyDelivery> deliveries;

  public KeyPeriods(List<KeyDelivery> deliveries) {
    this.deliveries = deliveries.stream().sorted(NEWEST_PERIOD_FIRST).toList();
  }

  /** Entrega cuja chave cobre a sequência; vazio se nenhuma chave foi entregue antes dela. */
  public Optional<KeyDelivery> keyFor(long sequence) {
    return deliveries.stream().filter(delivery -> delivery.fromSequence() <= sequence).findFirst();
  }
}
