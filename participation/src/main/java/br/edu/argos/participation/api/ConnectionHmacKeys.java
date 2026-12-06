package br.edu.argos.participation.api;

import java.util.UUID;

/**
 * Chave HMAC de uma entrega, recalculada a partir do segredo da API (SPEC-014, P-01; SPEC-015,
 * seção 7.8). O id da entrega é o do evento {@code hmac_key_reissued}. A chave nunca vai para log
 * nem para evento.
 */
public interface ConnectionHmacKeys {

  /** Chave em base64 padrão (RFC 4648), como foi entregue ao cliente. */
  String keyFor(UUID connectionId, UUID deliveryId);
}
