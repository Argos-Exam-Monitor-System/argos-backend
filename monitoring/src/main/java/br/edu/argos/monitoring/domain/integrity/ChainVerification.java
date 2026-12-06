package br.edu.argos.monitoring.domain.integrity;

import br.edu.argos.monitoring.domain.ClientEvent;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Conferência do HMAC encadeado de um evento gravado (RNF-21; SPEC-015, seção 7.8).
 *
 * <p>Regra do {@code hmac_anterior} (P-01, opção a): cada chave abre uma cadeia nova. O evento com
 * {@code sequence} igual ao {@code from_sequence} da entrega usa 64 zeros; os seguintes usam o
 * {@code hmac} do evento {@code s − 1}, que é do mesmo período de chave. Evento assinado cujo
 * anterior, no mesmo período, não tem HMAC não confere; evento assinado sem chave que o cubra
 * também não.
 *
 * <p>O evento só é conferido quando o anterior de que ele depende está gravado (Q-06); antes disso
 * o resultado é {@link Outcome#PENDING}, e a conferência acontece quando o anterior chegar.
 */
public final class ChainVerification {

  /** Resultado da conferência. */
  public enum Outcome {
    VALID,
    INVALID,
    /** O anterior ainda não foi gravado. */
    PENDING,
    /** Evento sem HMAC (PT-PD-06): não há o que conferir. */
    UNSIGNED
  }

  private ChainVerification() {}

  /**
   * Confere o evento.
   *
   * @param previous evento {@code s − 1} da conexão, se gravado
   * @param keys chave em base64 de uma entrega, por conexão e id da entrega
   */
  public static Outcome verify(
      ClientEvent event,
      Optional<ClientEvent> previous,
      KeyPeriods periods,
      BiFunction<UUID, UUID, String> keys) {
    if (!event.signed()) {
      return Outcome.UNSIGNED;
    }
    var delivery = periods.keyFor(event.sequence());
    if (delivery.isEmpty()) {
      return Outcome.INVALID;
    }
    String previousHmac;
    if (startsPeriod(event, delivery.get())) {
      previousHmac = EventChainHmac.GENESIS;
    } else if (previous.isEmpty()) {
      return Outcome.PENDING;
    } else if (!previous.get().signed()) {
      return Outcome.INVALID;
    } else {
      previousHmac = previous.get().hmac();
    }
    String expected;
    try {
      expected =
          EventChainHmac.compute(
              keys.apply(event.connectionId(), delivery.get().deliveryId()),
              previousHmac,
              event.hmacInput());
    } catch (IllegalArgumentException malformed) {
      // hmac_anterior fora do formato ou data sem representação canônica: não confere.
      return Outcome.INVALID;
    }
    return MessageDigest.isEqual(
            expected.getBytes(StandardCharsets.US_ASCII),
            event.hmac().getBytes(StandardCharsets.US_ASCII))
        ? Outcome.VALID
        : Outcome.INVALID;
  }

  /** O evento abre o período da sua chave e não depende do anterior. */
  public static boolean startsPeriod(ClientEvent event, KeyPeriods periods) {
    return periods
        .keyFor(event.sequence())
        .map(delivery -> startsPeriod(event, delivery))
        .orElse(false);
  }

  private static boolean startsPeriod(ClientEvent event, KeyDelivery delivery) {
    return event.sequence() == delivery.fromSequence();
  }
}
