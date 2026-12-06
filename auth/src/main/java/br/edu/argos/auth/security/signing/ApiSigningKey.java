package br.edu.argos.auth.security.signing;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.KeyUse;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chave ES256 da API (SPEC-014, seção 7.5, Q-11). Vem de {@code ARGOS_SIGNING_KEY}: chave privada
 * EC P-256 em PEM PKCS#8 com a chave pública embutida, como a gerada por {@code openssl genpkey
 * -algorithm EC -pkeyopt ec_paramgen_curve:P-256}. Sem ela, a aplicação não sobe, a não ser que
 * {@code argos.security.allow-ephemeral-secrets} seja verdadeiro (profiles {@code local} e {@code
 * test}); nesse caso, uma chave efêmera é gerada a cada subida. O {@code kid} é o thumbprint JWK
 * (RFC 7638), estável enquanto a chave for a mesma. O conteúdo da chave nunca vai para o log.
 */
final class ApiSigningKey {

  static final String VARIABLE = "ARGOS_SIGNING_KEY";
  static final String CURVE = "secp256r1";

  private static final Logger LOG = LoggerFactory.getLogger(ApiSigningKey.class);

  /**
   * Início da chave pública no ECPrivateKey da RFC 5915 para P-256: {@code [1]} com 68 bytes, BIT
   * STRING com 66 bytes, nenhum bit sobrando e ponto não comprimido ({@code 04}).
   */
  private static final byte[] PUBLIC_KEY_PREFIX = {(byte) 0xA1, 0x44, 0x03, 0x42, 0x00, 0x04};

  private static final int COORDINATE_LENGTH = 32;

  private final ECKey jwk;
  private final ECPrivateKey privateKey;
  private final ECPublicKey publicKey;

  private ApiSigningKey(ECPublicKey publicKey, ECPrivateKey privateKey) {
    this.publicKey = publicKey;
    this.privateKey = privateKey;
    try {
      this.jwk =
          new ECKey.Builder(Curve.P_256, publicKey)
              .keyUse(KeyUse.SIGNATURE)
              .algorithm(JWSAlgorithm.ES256)
              .keyIDFromThumbprint()
              .build();
    } catch (JOSEException exception) {
      throw new IllegalStateException(
          "Não foi possível calcular o kid da chave da API.", exception);
    }
  }

  /** Lê a chave configurada ou, se permitido, gera uma efêmera. */
  static ApiSigningKey load(String pem, boolean allowEphemeral) {
    if (pem == null || pem.isBlank()) {
      if (!allowEphemeral) {
        throw new IllegalStateException(
            VARIABLE
                + " é obrigatória fora dos profiles local e test: informe a chave privada EC"
                + " P-256 da API em PEM PKCS#8.");
      }
      var key = generate();
      LOG.warn(
          "{} ausente: usando chave efêmera de assinatura, kid {}. Tokens e assinaturas deixam"
              + " de valer quando a API reinicia.",
          VARIABLE,
          key.kid());
      return key;
    }
    return parse(pem);
  }

  static ApiSigningKey generate() {
    try {
      var generator = KeyPairGenerator.getInstance("EC");
      generator.initialize(new ECGenParameterSpec(CURVE));
      KeyPair pair = generator.generateKeyPair();
      return new ApiSigningKey((ECPublicKey) pair.getPublic(), (ECPrivateKey) pair.getPrivate());
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("Não foi possível gerar a chave EC P-256.", exception);
    }
  }

  static ApiSigningKey parse(String pem) {
    var der = decodePem(pem);
    try {
      var factory = KeyFactory.getInstance("EC");
      var privateKey = (ECPrivateKey) factory.generatePrivate(new PKCS8EncodedKeySpec(der));
      if (privateKey.getParams().getCurve().getField().getFieldSize() != 256) {
        throw new IllegalStateException(VARIABLE + " precisa ser uma chave da curva P-256.");
      }
      var point = embeddedPublicPoint(der);
      var publicKey =
          (ECPublicKey) factory.generatePublic(new ECPublicKeySpec(point, privateKey.getParams()));
      var key = new ApiSigningKey(publicKey, privateKey);
      key.checkPair();
      return key;
    } catch (GeneralSecurityException | ClassCastException exception) {
      throw new IllegalStateException(
          VARIABLE + " não é uma chave privada EC P-256 em PEM PKCS#8.", exception);
    }
  }

  String kid() {
    return jwk.getKeyID();
  }

  /** Chave pública com {@code kid}, {@code use} e {@code alg}, para o JWKS. */
  ECKey publicJwk() {
    return jwk.toPublicJWK();
  }

  ECKey signingJwk() {
    return new ECKey.Builder(jwk).privateKey(privateKey).build();
  }

  ECPrivateKey privateKey() {
    return privateKey;
  }

  ECPublicKey publicKey() {
    return publicKey;
  }

  private static byte[] decodePem(String pem) {
    var body =
        pem.replace("\\n", "\n")
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replaceAll("\\s", "");
    try {
      return Base64.getDecoder().decode(body);
    } catch (IllegalArgumentException exception) {
      throw new IllegalStateException(VARIABLE + " não está em PEM (base64).", exception);
    }
  }

  private static ECPoint embeddedPublicPoint(byte[] der) {
    for (var index = 0;
        index + PUBLIC_KEY_PREFIX.length + 2 * COORDINATE_LENGTH <= der.length;
        index++) {
      if (Arrays.equals(
          der,
          index,
          index + PUBLIC_KEY_PREFIX.length,
          PUBLIC_KEY_PREFIX,
          0,
          PUBLIC_KEY_PREFIX.length)) {
        var start = index + PUBLIC_KEY_PREFIX.length;
        var x = new BigInteger(1, Arrays.copyOfRange(der, start, start + COORDINATE_LENGTH));
        var y =
            new BigInteger(
                1,
                Arrays.copyOfRange(der, start + COORDINATE_LENGTH, start + 2 * COORDINATE_LENGTH));
        return new ECPoint(x, y);
      }
    }
    throw new IllegalStateException(
        VARIABLE
            + " não traz a chave pública; gere com openssl genpkey -algorithm EC -pkeyopt"
            + " ec_paramgen_curve:P-256.");
  }

  /** A chave pública embutida corresponde à privada. */
  private void checkPair() throws GeneralSecurityException {
    var probe = "argos-signing-key-check".getBytes(StandardCharsets.UTF_8);
    var signer = Signature.getInstance(ApiSignatures.ALGORITHM);
    signer.initSign(privateKey);
    signer.update(probe);
    var signature = signer.sign();
    var verifier = Signature.getInstance(ApiSignatures.ALGORITHM);
    verifier.initVerify(publicKey);
    verifier.update(probe);
    if (!verifier.verify(signature)) {
      throw new IllegalStateException(
          VARIABLE + ": a chave pública embutida não corresponde à chave privada.");
    }
  }
}
