package br.edu.argos.participation.domain;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Objects;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Chave HMAC de cada entrega, derivada do segredo da API sem ser gravada (SPEC-014, seção 7.5,
 * P-01): {@code HMAC-SHA256(segredo, "argos-hmac-key/v1\n" + connection_id + "\n" +
 * id_da_entrega)}, 32 bytes. O id da entrega é o do evento {@code hmac_key_reissued}, então a T20
 * recalcula a chave a partir dos eventos da conexão.
 */
public final class HmacKeyDerivation {

  /** Tamanho mínimo do segredo, igual ao da chave entregue. */
  public static final int MIN_SECRET_BYTES = 32;

  private static final String ALGORITHM = "HmacSHA256";
  private static final String LABEL = "argos-hmac-key/v1";

  private final byte[] secret;

  public HmacKeyDerivation(byte[] secret) {
    Objects.requireNonNull(secret, "secret");
    if (secret.length < MIN_SECRET_BYTES) {
      throw new IllegalArgumentException(
          "O segredo HMAC precisa de pelo menos " + MIN_SECRET_BYTES + " bytes.");
    }
    this.secret = secret.clone();
  }

  public byte[] keyFor(UUID connectionId, UUID deliveryId) {
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(deliveryId, "deliveryId");
    try {
      var mac = Mac.getInstance(ALGORITHM);
      mac.init(new SecretKeySpec(secret, ALGORITHM));
      return mac.doFinal(
          (LABEL + "\n" + connectionId + "\n" + deliveryId).getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("HMAC-SHA256 indisponível.", exception);
    }
  }
}
