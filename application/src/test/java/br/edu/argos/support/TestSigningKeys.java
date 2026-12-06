package br.edu.argos.support;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Chaves EC P-256 sintéticas, geradas no teste, no formato de {@code ARGOS_SIGNING_KEY} (SPEC-014,
 * Q-11). Nenhuma chave fica versionada.
 */
public final class TestSigningKeys {

  /** Cabeçalho do PKCS#8 P-256 do openssl, até o início da chave privada (RFC 5915). */
  private static final byte[] PKCS8_HEADER =
      HexFormat.of()
          .parseHex("308187020100301306072a8648ce3d020106082a8648ce3d030107046d306b0201010420");

  /** Chave pública embutida: {@code [1]}, BIT STRING e ponto não comprimido. */
  private static final byte[] PUBLIC_KEY_HEADER = HexFormat.of().parseHex("a14403420004");

  private TestSigningKeys() {}

  public static KeyPair generate(String curve) {
    try {
      var generator = KeyPairGenerator.getInstance("EC");
      generator.initialize(new ECGenParameterSpec(curve));
      return generator.generateKeyPair();
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException(exception);
    }
  }

  /** PEM de uma chave P-256 nova, como o de {@code openssl genpkey}. */
  public static String opensslPem() {
    return opensslPem(generate("secp256r1"));
  }

  /** PKCS#8 com a chave pública embutida, no formato de {@code openssl genpkey}. */
  public static String opensslPem(KeyPair pair) {
    var privateKey = (ECPrivateKey) pair.getPrivate();
    var publicKey = (ECPublicKey) pair.getPublic();
    var der = new ByteArrayOutputStream();
    der.writeBytes(PKCS8_HEADER);
    der.writeBytes(fixed(privateKey.getS()));
    der.writeBytes(PUBLIC_KEY_HEADER);
    der.writeBytes(fixed(publicKey.getW().getAffineX()));
    der.writeBytes(fixed(publicKey.getW().getAffineY()));
    return pem(der.toByteArray());
  }

  public static String pem(byte[] der) {
    return "-----BEGIN PRIVATE KEY-----\n"
        + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(der)
        + "\n-----END PRIVATE KEY-----\n";
  }

  private static byte[] fixed(BigInteger value) {
    var bytes = value.toByteArray();
    var fixed = new byte[32];
    var length = Math.min(bytes.length, 32);
    System.arraycopy(bytes, bytes.length - length, fixed, 32 - length, length);
    return fixed;
  }
}
