package br.edu.argos.auth.security.signing;

import br.edu.argos.auth.api.ApiSignature;
import br.edu.argos.auth.api.ApiSigner;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.util.Base64;

/**
 * ES256 destacado: ECDSA P-256 com SHA-256, assinatura R ‖ S de 64 bytes (RFC 7518, seção 3.4) em
 * base64url sem preenchimento (SPEC-014, seção 7.4, Q-09).
 */
final class ApiSignatures implements ApiSigner {

  /** R ‖ S em vez de DER, como no JWS. */
  static final String ALGORITHM = "SHA256withECDSAinP1363Format";

  private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

  private final ApiSigningKey key;

  ApiSignatures(ApiSigningKey key) {
    this.key = key;
  }

  @Override
  public ApiSignature sign(byte[] content) {
    try {
      var signer = Signature.getInstance(ALGORITHM);
      signer.initSign(key.privateKey());
      signer.update(content);
      return new ApiSignature(ENCODER.encodeToString(signer.sign()), key.kid());
    } catch (GeneralSecurityException exception) {
      throw new IllegalStateException("Falha ao assinar com a chave da API.", exception);
    }
  }

  @Override
  public String kid() {
    return key.kid();
  }

  @Override
  public boolean verify(byte[] content, String signature) {
    if (signature == null || signature.isEmpty()) {
      return false;
    }
    try {
      var decoded = DECODER.decode(signature);
      var verifier = Signature.getInstance(ALGORITHM);
      verifier.initVerify(key.publicKey());
      verifier.update(content);
      return verifier.verify(decoded);
    } catch (IllegalArgumentException | GeneralSecurityException exception) {
      return false;
    }
  }
}
