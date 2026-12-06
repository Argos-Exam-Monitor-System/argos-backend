package br.edu.argos.monitoring.domain.integrity;

import br.edu.argos.sessions.api.CanonicalJson;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * HMAC encadeado dos eventos do cliente, na forma canônica do contrato de eventos e integridade
 * (decisões {@code T16}, {@code 0412-HMAC} e {@code 0412-classification}; SPEC-012).
 *
 * <p>A mensagem junta, nesta ordem e separados por {@code \n}: {@code hmac_anterior}, {@code id},
 * {@code connection_id}, {@code sequence}, {@code occurred_at}, {@code type}, {@code
 * classification}, {@code blacklist_item}, {@code blacklist_version}, {@code data}, {@code
 * evidence_id} e {@code evidence_sha256}. O resultado é o HMAC-SHA256 da mensagem em UTF-8, com a
 * chave decodificada do base64, em hexadecimal minúsculo.
 *
 * <p>Só calcula: a conferência da cadeia na recepção fica em {@link ChainVerification} (T20,
 * SPEC-015). A chave, a mensagem e o {@code data} não são registrados em log nem em mensagens de
 * erro.
 */
public final class EventChainHmac {

  /**
   * {@code hmac_anterior} do primeiro evento da conexão ({@code sequence} 1) e do primeiro evento
   * de cada chave nova (SPEC-015, P-01).
   */
  public static final String GENESIS = "0".repeat(64);

  private static final String ALGORITHM = "HmacSHA256";
  private static final Pattern HMAC_HEX = Pattern.compile("[0-9a-f]{64}");
  private static final DateTimeFormatter UTC_SECONDS = DateTimeFormatter.ISO_INSTANT;

  private EventChainHmac() {}

  /**
   * Calcula o HMAC do evento.
   *
   * @param keyBase64 chave da conexão em base64 padrão (RFC 4648)
   * @param previousHmac HMAC do evento anterior, ou {@link #GENESIS} no primeiro
   * @throws IllegalArgumentException se a chave não for base64 válido e não vazio, ou se {@code
   *     previousHmac} não tiver 64 caracteres hexadecimais minúsculos
   */
  public static String compute(String keyBase64, String previousHmac, EventHmacInput event) {
    var key = decodeKey(keyBase64);
    var message = canonicalMessage(previousHmac, event);
    try {
      var mac = Mac.getInstance(ALGORITHM);
      mac.init(new SecretKeySpec(key, ALGORITHM));
      return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
      throw new IllegalStateException("HMAC-SHA256 indisponível na JVM.", exception);
    }
  }

  /**
   * Monta a mensagem canônica do evento.
   *
   * @throws IllegalArgumentException se {@code previousHmac} não tiver 64 caracteres hexadecimais
   *     minúsculos, ou se {@code data} tiver valor sem representação em JSON
   */
  public static String canonicalMessage(String previousHmac, EventHmacInput event) {
    if (previousHmac == null || !HMAC_HEX.matcher(previousHmac).matches()) {
      throw new IllegalArgumentException(
          "hmac_anterior precisa ter 64 caracteres hexadecimais minúsculos.");
    }
    Objects.requireNonNull(event, "event");
    return String.join(
        "\n",
        previousHmac,
        text(event.id()),
        text(event.connectionId()),
        text(event.sequence()),
        occurredAt(event.occurredAt()),
        text(event.type()),
        event.classification() == null ? "" : event.classification().jsonValue(),
        text(event.blacklistItem()),
        text(event.blacklistVersion()),
        event.data() == null ? "" : CanonicalJson.serialize(event.data()),
        text(event.evidenceId()),
        text(event.evidenceSha256()));
  }

  /** UTC, com {@code Z} e sem fração de segundo; a fração é truncada (SPEC-012, P-04). */
  private static String occurredAt(Instant occurredAt) {
    return occurredAt == null ? "" : UTC_SECONDS.format(occurredAt.truncatedTo(ChronoUnit.SECONDS));
  }

  /** UUID em minúsculas com hífens e inteiros em decimal (SPEC-012, P-02 e P-03). */
  private static String text(Object value) {
    return value == null ? "" : value.toString();
  }

  private static byte[] decodeKey(String keyBase64) {
    byte[] key;
    try {
      key = keyBase64 == null ? new byte[0] : Base64.getDecoder().decode(keyBase64);
    } catch (IllegalArgumentException exception) {
      // Sem a causa: a mensagem do decodificador cita um caractere da chave.
      throw new IllegalArgumentException("Chave HMAC não é base64 válido.");
    }
    if (key.length == 0) {
      throw new IllegalArgumentException("Chave HMAC vazia.");
    }
    return key;
  }
}
