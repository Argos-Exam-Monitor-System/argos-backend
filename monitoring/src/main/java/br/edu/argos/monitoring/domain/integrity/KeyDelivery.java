package br.edu.argos.monitoring.domain.integrity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Uma entrega da chave HMAC, lida do evento {@code hmac_key_reissued} da conexão (SPEC-014, P-01 e
 * Q-12): o id do evento é o id da entrega, de onde a chave é derivada.
 *
 * @param fromSequence primeira sequência assinada com esta chave
 */
public record KeyDelivery(UUID deliveryId, long fromSequence, Instant deliveredAt) {

  public KeyDelivery {
    Objects.requireNonNull(deliveryId, "deliveryId");
    Objects.requireNonNull(deliveredAt, "deliveredAt");
  }
}
