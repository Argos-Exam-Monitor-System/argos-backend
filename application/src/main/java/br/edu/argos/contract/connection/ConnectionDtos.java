package br.edu.argos.contract.connection;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.ContractEnums.EventClassification;
import br.edu.argos.contract.common.CrossFieldRules;
import br.edu.argos.contract.common.CrossFieldValid;
import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * DTOs do lote de eventos (T20) e o payload do token da prova. O heartbeat e o JWKS saíram para os
 * módulos {@code participation} e {@code auth} na T15 (SPEC-014).
 */
public final class ConnectionDtos {

  static final String SHA256_HEX = "[0-9a-f]{64}";

  private ConnectionDtos() {}

  @Schema(description = "Lote de eventos do cliente (T20).")
  public record EventBatchRequest(
      @Schema(description = "Eventos em ordem de sequência. Proposta: até 100 por lote.")
          @NotEmpty
          @Size(max = 100)
          List<@Valid ClientEvent> events) {}

  @Schema(
      description =
          "Evento observado pelo cliente. É um fato observado, não conclusão de fraude (RN-08).")
  @CrossFieldValid
  public record ClientEvent(
      @Schema(
              description = "Id gerado pelo cliente; torna a retransmissão idempotente (RNF-07).",
              example = ExampleValues.EVENT_ID)
          @NotNull
          UUID id,
      @JsonProperty("connection_id")
          @Schema(
              description = "Conexão; igual ao `{id}` da rota, senão 400 (Proposta).",
              example = ExampleValues.CONNECTION_ID)
          @NotNull
          UUID connectionId,
      @Schema(
              description = "Sequência contínua por conexão, começando em 1 (Proposta; RNF-08).",
              example = "42")
          @NotNull
          @Positive
          Long sequence,
      @JsonProperty("occurred_at")
          @Schema(
              description = "Horário de ocorrência calculado a partir do `server_time` (RNF-08).",
              example = ExampleValues.OCCURRED_AT)
          @NotNull
          Instant occurredAt,
      @Schema(
              description = "Tipo do evento. O catálogo de tipos ainda não foi fechado (Q-10).",
              example = "process_started")
          @NotBlank
          @Size(max = 80)
          String type,
      @Schema(description = "Classificação feita pelo cliente (RF-35).", example = "alert") @NotNull
          EventClassification classification,
      @JsonProperty("blacklist_item")
          @Schema(
              description = "Item da blacklist que gerou o alerta.",
              example = "Programa de IA Exemplo")
          @Size(max = 150)
          String blacklistItem,
      @JsonProperty("blacklist_version")
          @Schema(
              description = "Versão da blacklist usada; a API a reaplica (RF-39).",
              example = "2")
          @PositiveOrZero
          Integer blacklistVersion,
      @Schema(
              description = "Dados observados.",
              example = "{\"name\":\"iaexemplo.exe\",\"original_name\":\"iaexemplo.exe\"}",
              additionalProperties = Schema.AdditionalPropertiesValue.TRUE)
          @NotNull
          Map<String, Object> data,
      @Schema(
              description =
                  "HMAC encadeado em hex (RNF-21), na forma canônica do contrato de eventos e"
                      + " integridade do argos-infra (decisões T16 e 0412-HMAC).",
              example = ExampleValues.HMAC)
          @NotNull
          @Pattern(regexp = SHA256_HEX)
          String hmac,
      @JsonProperty("evidence_id")
          @Schema(
              description =
                  "Só no evento de print: o alerta que disparou a captura (RF-36). Cada captura"
                      + " gera um novo evento (PD-07 do Plano v5.6). O arquivo vai para o Serviço"
                      + " de Evidências e é gravado no MinIO com a chave"
                      + " `sessoes/{session_id}/{participation_id}/{evidence_id}.jpg`, com `session_id` e"
                      + " `participation_id` lidos do token da prova e `evidence_id` igual a este"
                      + " campo (Revisão de 01/12).",
              example = ExampleValues.EVIDENCE_ID)
          UUID evidenceId,
      @JsonProperty("evidence_sha256")
          @Schema(
              description = "Só no evento de print: SHA-256 do JPEG em hex (RNF-22).",
              example = ExampleValues.EVIDENCE_SHA256)
          @Pattern(regexp = SHA256_HEX)
          String evidenceSha256)
      implements CrossFieldRules {

    /** {@code evidence_id} e {@code evidence_sha256} só existem juntos, no evento de print. */
    @Override
    public Map<String, String> crossFieldViolations() {
      if (evidenceId != null && evidenceSha256 == null) {
        return Map.of("evidenceSha256", "é obrigatório quando evidence_id é informado");
      }
      if (evidenceId == null && evidenceSha256 != null) {
        return Map.of("evidenceId", "é obrigatório quando evidence_sha256 é informado");
      }
      return Map.of();
    }
  }

  @Schema(description = "Lote aceito e publicado com confirmação do broker (Proposta).")
  public record EventBatchAccepted(
      @Schema(
              description = "Quantidade de eventos aceitos.",
              example = "2",
              requiredMode = REQUIRED)
          int accepted,
      @JsonProperty("received_at")
          @Schema(
              description = "Horário de recebimento na API.",
              example = ExampleValues.RECEIVED_AT,
              requiredMode = REQUIRED)
          Instant receivedAt) {}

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
