package br.edu.argos.auth.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Corpo de {@code GET /.well-known/jwks.json}, com os mesmos nomes e anotações do contrato da T05
 * (SPEC-006), para que o schema publicado continue o mesmo.
 */
public final class JwksDtos {

  /** Valores fictícios dos exemplos publicados no Swagger, iguais aos da T05. */
  static final String KEY_ID = "argos-2026-12";

  static final String JWK_X = "L4FOjSO3XX_oCiHHSsNJ03kE3wfV-lNLlT50UiizQ4U";
  static final String JWK_Y = "-FM2kVUNzUF6a94g16MCTWxpAJ__o8mIbGAGyF6YTCY";

  private JwksDtos() {}

  @Schema(description = "Conjunto de chaves públicas (RFC 7517). Exemplo sintético.")
  public record JwkSet(@Schema(requiredMode = REQUIRED) List<Jwk> keys) {

    public JwkSet {
      keys = keys == null ? null : Collections.unmodifiableList(new ArrayList<>(keys));
    }
  }

  @Schema(
      description =
          "Chave pública EC P-256 da API, usada em ES256 no token da prova e na blacklist"
              + " (API-Q-07).")
  public record Jwk(
      @Schema(example = "EC", requiredMode = REQUIRED) String kty,
      @Schema(example = "P-256") String crv,
      @Schema(example = KEY_ID, requiredMode = REQUIRED) String kid,
      @Schema(example = "sig") String use,
      @Schema(example = "ES256") String alg,
      @Schema(example = JWK_X) String x,
      @Schema(example = JWK_Y) String y) {}
}
