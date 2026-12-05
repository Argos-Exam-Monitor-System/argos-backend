package br.edu.argos.auth.security.signing;

import java.util.List;
import java.util.Objects;

/**
 * Chaves públicas da API para o JWKS ({@code GET /.well-known/jwks.json}): só a chave vigente,
 * usada no token da prova e na assinatura da blacklist (SPEC-014, seção 7.5).
 */
public final class ApiPublicKeys {

  private final ApiSigningKey key;

  ApiPublicKeys(ApiSigningKey key) {
    this.key = key;
  }

  public List<PublicJwk> keys() {
    var jwk = key.publicJwk();
    return List.of(
        new PublicJwk(
            jwk.getKeyType().getValue(),
            jwk.getCurve().getName(),
            jwk.getKeyID(),
            jwk.getKeyUse().identifier(),
            jwk.getAlgorithm().getName(),
            jwk.getX().toString(),
            jwk.getY().toString()));
  }

  /** Chave pública EC no formato da RFC 7517. */
  public record PublicJwk(
      String kty, String crv, String kid, String use, String alg, String x, String y) {

    public PublicJwk {
      Objects.requireNonNull(kty, "kty");
      Objects.requireNonNull(kid, "kid");
    }
  }
}
