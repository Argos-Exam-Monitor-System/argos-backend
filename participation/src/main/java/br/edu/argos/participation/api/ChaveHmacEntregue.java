package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O heartbeat entregou uma chave HMAC nova à conexão (PT-PD-06; SPEC-014, seção 7.5, Q-04 e Q-12).
 * Publicado na transação do heartbeat; o módulo {@code monitoring} grava o evento do servidor
 * {@code hmac_key_reissued} com o id {@code deliveryId}. A chave não viaja no evento: ela é
 * derivada do segredo da API, da conexão e de {@code deliveryId} (P-01), e a T20 a recalcula para
 * verificar os eventos de sequência maior ou igual a {@code fromSequence}.
 *
 * @param deliveryId id da entrega, que também é o id do evento {@code hmac_key_reissued}
 * @param fromSequence primeira sequência assinada com a nova chave ({@code last_sequence} + 1)
 */
public record ChaveHmacEntregue(
    UUID participationId,
    UUID sessionId,
    UUID connectionId,
    UUID deliveryId,
    long fromSequence,
    Instant deliveredAt) {

  public ChaveHmacEntregue {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(deliveryId, "deliveryId");
    Objects.requireNonNull(deliveredAt, "deliveredAt");
    if (fromSequence < 1) {
      throw new IllegalArgumentException("A sequência começa em 1.");
    }
  }
}
