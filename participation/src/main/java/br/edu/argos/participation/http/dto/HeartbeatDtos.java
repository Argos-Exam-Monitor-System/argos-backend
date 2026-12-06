package br.edu.argos.participation.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.participation.http.dto.SharedSchemas.BlacklistCategory;
import br.edu.argos.participation.http.dto.SharedSchemas.ParticipationStatus;
import br.edu.argos.participation.http.dto.SharedSchemas.RecognitionRules;
import br.edu.argos.participation.http.dto.SharedSchemas.SessionStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonRawValue;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;
import java.util.UUID;

/**
 * DTOs do heartbeat (SPEC-006, seção 7.8; SPEC-014, seções 7.2 e 7.3), com os nomes do contrato da
 * T05.
 */
public final class HeartbeatDtos {

  private HeartbeatDtos() {}

  @Schema(description = "Sinal de presença do cliente (Proposta).")
  public record HeartbeatRequest(
      @JsonProperty("last_sequence")
          @Schema(
              description = "Última sequência de evento gerada pelo cliente nesta conexão.",
              example = "42")
          @NotNull
          @PositiveOrZero
          Long lastSequence,
      @JsonProperty("blacklist_version")
          @Schema(
              description = "Versão da blacklist que o cliente tem; 0 quando não tem nenhuma.",
              example = "1")
          @NotNull
          @PositiveOrZero
          Integer blacklistVersion,
      @JsonProperty("has_credentials")
          @Schema(
              description =
                  "O cliente já tem em memória a chave HMAC (e o token da prova). Com `false` e"
                      + " monitoramento autorizado, a API entrega uma chave HMAC nova.",
              example = "false")
          @NotNull
          Boolean hasCredentials) {}

  @Schema(
      description =
          "Estado que o cliente precisa para monitorar (T15). `blacklist`, `proof_token` e"
              + " `hmac_key` só vêm com monitoramento autorizado: sessão em andamento,"
              + " participação aprovada e conexão aberta (RN-06). `blacklist` vem só quando a"
              + " versão do pedido é outra; `proof_token`, em todo heartbeat autorizado;"
              + " `hmac_key`, só com `has_credentials=false`.")
  public record HeartbeatResponse(
      @JsonProperty("session_status")
          @Schema(
              description = "Estado da sessão.",
              example = "in_progress",
              requiredMode = REQUIRED)
          SessionStatus sessionStatus,
      @JsonProperty("participation_status")
          @Schema(
              description = "Estado da participação.",
              example = "approved",
              requiredMode = REQUIRED)
          ParticipationStatus participationStatus,
      @Schema(
              description =
                  "Horário-limite vigente. O cliente encerra a coleta nele, mesmo sem rede"
                      + " (RNF-24). Uma alteração chega no heartbeat seguinte (CT-017).",
              example = Examples.DEADLINE,
              requiredMode = REQUIRED)
          Instant deadline,
      @JsonProperty("server_time")
          @Schema(
              description =
                  "Horário da API. O cliente calcula `occurred_at` a partir dele, sem depender do"
                      + " relógio local (RNF-08).",
              example = Examples.SERVER_TIME,
              requiredMode = REQUIRED)
          Instant serverTime,
      @JsonProperty("blacklist_version")
          @Schema(
              description = "Versão vigente da blacklist da sessão.",
              example = "2",
              requiredMode = REQUIRED)
          int blacklistVersion,
      @Schema(
              description =
                  "Blacklist completa, só quando a versão do pedido é outra e o monitoramento"
                      + " está autorizado (RF-25, RNF-29).")
          SignedBlacklist blacklist,
      @JsonProperty("proof_token")
          @Schema(
              description =
                  "Token da prova: JWT ES256 (B6) que o cliente apresenta ao Serviço de Evidências"
                      + " no envio do print. O `kid` do cabeçalho aponta para o JWKS. O payload"
                      + " segue o schema `ProofTokenClaims`: `iss`, `aud`, `jti`, `iat`, `exp`,"
                      + " `session_id`, `participation_id` e `connection_id`; o serviço monta a"
                      + " chave do print com essas claims. `exp` é o horário-limite vigente mais"
                      + " 10 minutos (RN-18). Vem em todo heartbeat com monitoramento autorizado,"
                      + " então acompanha a alteração do horário-limite; o cliente guarda o mais"
                      + " recente. Depois do fim, nenhum token novo: o último vale até o próprio"
                      + " `exp`.",
              example = Examples.PROOF_TOKEN)
          String proofToken,
      @JsonProperty("hmac_key")
          @Schema(
              description =
                  "Chave HMAC de 32 bytes em base64, mantida só em memória pelo cliente"
                      + " (RNF-21). Cada entrega é uma chave nova, usada a partir de"
                      + " `last_sequence` + 1, e gera o evento do servidor `hmac_key_reissued`"
                      + " (PD-06 do Plano v5.6).",
              example = Examples.HMAC_KEY)
          String hmacKey) {}

  @Schema(
      description =
          "Blacklist da sessão, versionada e assinada pela API (RNF-29). A assinatura ES256 cobre"
              + " os bytes UTF-8 do JSON canônico (RFC 8785) de `{version, items}` (API-Q-07).")
  public record SignedBlacklist(
      @Schema(description = "Versão da blacklist.", example = "2", requiredMode = REQUIRED)
          int version,
      @ArraySchema(
              arraySchema =
                  @Schema(
                      description =
                          "Itens do preset mais os sinais gerais, sempre ativos (RN-19), em JSON"
                              + " canônico.",
                      requiredMode = REQUIRED),
              schema = @Schema(implementation = BlacklistItem.class))
          @JsonRawValue
          String items,
      @Schema(
              description =
                  "Assinatura ES256 da API: R ‖ S (64 bytes, RFC 7518, seção 3.4) em base64url"
                      + " sem preenchimento.",
              example = Examples.BLACKLIST_SIGNATURE,
              requiredMode = REQUIRED)
          String signature,
      @Schema(
              description = "Id da chave pública no JWKS.",
              example = Examples.KEY_ID,
              requiredMode = REQUIRED)
          String kid) {}

  @Schema(description = "Item da blacklist entregue ao cliente (Proposta).")
  public record BlacklistItem(
      @Schema(
              description = "Id do item.",
              example = Examples.CATALOG_ITEM_ID,
              requiredMode = REQUIRED)
          UUID id,
      @Schema(
              description = "Nome exibido.",
              example = "Programa de IA Exemplo",
              requiredMode = REQUIRED)
          String name,
      @Schema(description = "Categoria.", example = "program", requiredMode = REQUIRED)
          BlacklistCategory category,
      @Schema(description = "Origem do item.", example = "catalog", requiredMode = REQUIRED)
          BlacklistItemSource source,
      @Schema(requiredMode = REQUIRED) RecognitionRules rules) {}

  /** Origem do item da blacklist. */
  @Schema(enumAsRef = true, description = "Origem do item: catálogo ou item livre do preset.")
  public enum BlacklistItemSource {
    catalog,
    free
  }
}
