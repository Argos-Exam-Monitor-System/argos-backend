package br.edu.argos.auth.api;

import java.util.Objects;

/**
 * Assinatura destacada da API (SPEC-014, seção 7.4): ECDSA P-256 com SHA-256 no formato JWS (R ‖ S,
 * RFC 7518, seção 3.4), em base64url sem preenchimento.
 *
 * @param value assinatura em base64url
 * @param kid id da chave pública no JWKS ({@code /.well-known/jwks.json})
 */
public record ApiSignature(String value, String kid) {

  public ApiSignature {
    Objects.requireNonNull(value, "value");
    Objects.requireNonNull(kid, "kid");
  }
}
