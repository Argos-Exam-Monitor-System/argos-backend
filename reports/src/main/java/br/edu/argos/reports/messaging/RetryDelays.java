package br.edu.argos.reports.messaging;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Esperas do consumidor antes do {@code nack} (MQ-RT-18, {@code 0412-espera}; SPEC-015, seção 7.5;
 * SPEC-022, seção 7.7): 5 s na primeira falha e 15 s na segunda. Na terceira não há espera: o
 * broker manda a mensagem para a DLQ pelo {@code x-delivery-limit: 2}. A mensagem nunca é
 * republicada.
 */
final class RetryDelays {

  private final List<Duration> delays;

  private RetryDelays(List<Duration> delays) {
    this.delays = List.copyOf(delays);
  }

  /**
   * Lê a lista separada por vírgulas, em segundos ({@code 5s}), milissegundos ({@code 200ms}) ou
   * ISO-8601 ({@code PT5S}).
   */
  static RetryDelays parse(String text) {
    var delays = new ArrayList<Duration>();
    for (var part : text.split(",")) {
      var value = part.strip().toLowerCase(Locale.ROOT);
      if (value.isEmpty()) {
        continue;
      }
      if (value.startsWith("pt")) {
        delays.add(Duration.parse(value.toUpperCase(Locale.ROOT)));
      } else if (value.endsWith("ms")) {
        delays.add(Duration.ofMillis(Long.parseLong(value.substring(0, value.length() - 2))));
      } else if (value.endsWith("s")) {
        delays.add(Duration.ofSeconds(Long.parseLong(value.substring(0, value.length() - 1))));
      } else {
        throw new IllegalArgumentException("Espera inválida em argos.reports.retry-delays.");
      }
    }
    return new RetryDelays(delays);
  }

  /**
   * Espera antes de devolver a mensagem que falhou.
   *
   * @param deliveryCount valor de {@code x-delivery-count}: entregas anteriores que falharam
   */
  Duration before(long deliveryCount) {
    return deliveryCount >= 0 && deliveryCount < delays.size()
        ? delays.get((int) deliveryCount)
        : Duration.ZERO;
  }
}
