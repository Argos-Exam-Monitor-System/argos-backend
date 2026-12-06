package br.edu.argos.contract.connection;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * Payload do token da prova, publicado no Swagger. O heartbeat e o JWKS saíram para os módulos
 * {@code participation} e {@code auth} na T15 (SPEC-014), e o lote de eventos para o módulo {@code
 * monitoring} na T20 (SPEC-015).
 */
public final class ConnectionDtos {

  private ConnectionDtos() {}

  @Schema(
      description =
          "Payload do token da prova (JWT ES256, emitido pela T15; API-Q-07). Claims da revisão"
              + " de 01/12. O Serviço de Evidências valida a assinatura"
              + " pelo JWKS, confere `aud` e `exp` e monta a chave do print com `session_id`,"
              + " `participation_id` e o `evidence_id` da rota de envio.")
  public record ProofTokenClaims(
      @Schema(description = "Emissor.", example = "argos-api", requiredMode = REQUIRED) String iss,
      @Schema(description = "Destinatário.", example = "argos-evidence", requiredMode = REQUIRED)
          String aud,
      @Schema(
              description = "Id único do token.",
              example = ExampleValues.PROOF_TOKEN_ID,
              requiredMode = REQUIRED)
          UUID jti,
      @Schema(
              description = "Emissão, em segundos desde 1970-01-01T00:00:00Z.",
              example = ExampleValues.PROOF_TOKEN_IAT,
              requiredMode = REQUIRED)
          long iat,
      @Schema(
              description =
                  "Expiração, em segundos desde 1970-01-01T00:00:00Z: horário-limite vigente mais"
                      + " 10 minutos (RN-18). Depois do fim, a API não emite token novo (SPEC-014,"
                      + " Q-08): o último continua válido até o próprio `exp`, que nunca é anterior"
                      + " ao fim mais 10 minutos, e a API confere o prazo de 10 minutos depois do"
                      + " fim ao consumir `api.evidencias.recebidas` (T23).",
              example = ExampleValues.PROOF_TOKEN_EXP,
              requiredMode = REQUIRED)
          long exp,
      @JsonProperty("session_id")
          @Schema(
              description = "Sessão; primeiro segmento da chave do print.",
              example = ExampleValues.SESSION_ID,
              requiredMode = REQUIRED)
          UUID sessionId,
      @JsonProperty("participation_id")
          @Schema(
              description = "Participação (Participacoes.id); segundo segmento da chave do print.",
              example = ExampleValues.PARTICIPATION_ID,
              requiredMode = REQUIRED)
          UUID participationId,
      @JsonProperty("connection_id")
          @Schema(
              description =
                  "Conexão dona do token; o envio de outra conexão é rejeitado (EVD-013).",
              example = ExampleValues.CONNECTION_ID,
              requiredMode = REQUIRED)
          UUID connectionId) {}
}
