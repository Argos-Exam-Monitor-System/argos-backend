package br.edu.argos.sessions.api;

import java.util.Objects;

/**
 * Versão vigente da blacklist, assinada pela API (RF-25, RNF-29, API-Q-07; SPEC-014, seção 7.4). A
 * assinatura ES256 cobre os bytes UTF-8 do JSON canônico (RFC 8785) de {@code {"version": version,
 * "items": items}}.
 *
 * @param itemsJson os itens em JSON canônico, para irem à resposta sem conversão
 * @param signature R ‖ S em base64url sem preenchimento
 * @param kid id da chave no JWKS
 */
public record SignedBlacklist(int version, String itemsJson, String signature, String kid) {

  public SignedBlacklist {
    Objects.requireNonNull(itemsJson, "itemsJson");
    Objects.requireNonNull(signature, "signature");
    Objects.requireNonNull(kid, "kid");
  }
}
