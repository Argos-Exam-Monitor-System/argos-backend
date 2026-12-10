package br.edu.argos.auth.http.controllers;

import br.edu.argos.auth.http.dto.JwksDtos.Jwk;
import br.edu.argos.auth.http.dto.JwksDtos.JwkSet;
import br.edu.argos.auth.security.signing.ApiPublicKeys;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chave pública da API (SPEC-014, seção 7.5), fora de {@code /api/v1}. Rota pública: o Serviço de
 * Evidências valida o token da prova e o cliente confere a assinatura da blacklist pelo {@code
 * kid}.
 */
@RestController
@Tag(name = "Connections")
class JwksController {

  private final ApiPublicKeys publicKeys;

  JwksController(ApiPublicKeys publicKeys) {
    this.publicKeys = publicKeys;
  }

  @GetMapping("/.well-known/jwks.json")
  @Operation(
      summary = "Obter as chaves públicas da API",
      description =
          "Rota pública. O Serviço de Evidências valida o token da prova, e o cliente confere a"
              + " assinatura da blacklist, pelo `kid` (ES256; API-Q-07).")
  @ApiResponse(responseCode = "200", description = "Chaves públicas vigentes.")
  JwkSet jwks() {
    return new JwkSet(
        publicKeys.keys().stream()
            .map(
                key ->
                    new Jwk(
                        key.kty(), key.crv(), key.kid(), key.use(), key.alg(), key.x(), key.y()))
            .toList());
  }
}
