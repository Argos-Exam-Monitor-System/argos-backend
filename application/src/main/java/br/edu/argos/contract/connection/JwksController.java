package br.edu.argos.contract.connection;

import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.connection.ConnectionDtos.Jwk;
import br.edu.argos.contract.connection.ConnectionDtos.JwkSet;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo da chave pública (T15) (SPEC-006). Rota fora de /api/v1. */
@RestController
@ExampleContract
@Tag(name = "Connections")
class JwksController {

  static final JwkSet JWKS =
      new JwkSet(
          List.of(
              new Jwk(
                  "EC",
                  "P-256",
                  ExampleValues.KEY_ID,
                  "sig",
                  "ES256",
                  ExampleValues.JWK_X,
                  ExampleValues.JWK_Y)));

  @GetMapping("/.well-known/jwks.json")
  @Operation(
      summary = "Obter as chaves públicas da API",
      description =
          "Rota pública. O Serviço de Evidências valida o token da prova, e o cliente confere a"
              + " assinatura da blacklist, pelo `kid` (T15). Caminho e uso pelo cliente:"
              + " Proposta.")
  @ApiResponse(responseCode = "200", description = "Chaves públicas vigentes.")
  JwkSet jwks() {
    return JWKS;
  }
}
