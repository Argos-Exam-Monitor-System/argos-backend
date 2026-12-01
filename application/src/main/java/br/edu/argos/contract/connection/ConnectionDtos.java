package br.edu.argos.contract.connection;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.CommonDtos.RecognitionRules;
import br.edu.argos.contract.common.ContractEnums.BlacklistCategory;
import br.edu.argos.contract.common.ContractEnums.EventClassification;
import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ContractEnums.SessionStatus;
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

/** DTOs do heartbeat (T15), do lote de eventos (T20) e da chave pública (T15). */
public final class ConnectionDtos {

  static final String SHA256_HEX = "[0-9a-f]{64}";

  private ConnectionDtos() {}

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
              description = "O cliente já tem em memória o token da prova e a chave HMAC.",
              example = "false")
          @NotNull
          Boolean hasCredentials) {}

  @Schema(
      description =
          "Estado que o cliente precisa para monitorar (T15). `blacklist` vem só quando a versão"
              + " muda; `proof_token` e `hmac_key` vêm só quando o cliente ainda não os tem.")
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
                      + " (RNF-24).",
              example = ExampleValues.DEADLINE,
              requiredMode = REQUIRED)
          Instant deadline,
      @JsonProperty("server_time")
          @Schema(
              description =
                  "Horário da API. O cliente calcula `occurred_at` a partir dele, sem depender do"
                      + " relógio local (RNF-08).",
              example = ExampleValues.SERVER_TIME,
              requiredMode = REQUIRED)
          Instant serverTime,
      @JsonProperty("blacklist_version")
          @Schema(
              description = "Versão vigente da blacklist da sessão.",
              example = "2",
              requiredMode = REQUIRED)
          int blacklistVersion,
      @Schema(description = "Blacklist completa, só quando a versão muda (RF-25, RNF-29).")
          SignedBlacklist blacklist,
      @JsonProperty("proof_token")
          @Schema(
              description =
                  "Token da prova: JWT com chave assimétrica (B6), válido até 10 minutos depois do"
                      + " fim da sessão, só para evidências pendentes (RN-18). O `kid` aponta para"
                      + " o JWKS. Vem no primeiro heartbeat depois da aprovação ou de um reinício"
                      + " (Proposta).",
              example = ExampleValues.PROOF_TOKEN)
          String proofToken,
      @JsonProperty("hmac_key")
          @Schema(
              description =
                  "Chave HMAC em base64, mantida só em memória pelo cliente (RNF-21). Cada entrega"
                      + " é uma chave nova, usada a partir de `last_sequence` + 1 (Revisão de"
                      + " 01/12; PD-06 do Plano v5.6).",
              example = ExampleValues.HMAC_KEY)
          String hmacKey) {}

  @Schema(description = "Blacklist da sessão, versionada e assinada pela API (RNF-29).")
  public record SignedBlacklist(
      @Schema(description = "Versão da blacklist.", example = "2", requiredMode = REQUIRED)
          int version,
      @Schema(
              description = "Itens do preset mais os sinais gerais, sempre ativos (RN-19).",
              requiredMode = REQUIRED)
          List<BlacklistItem> items,
      @Schema(
              description =
                  "Assinatura da API em base64url. Conteúdo assinado e algoritmo: T15 (Q-07).",
              example = ExampleValues.BLACKLIST_SIGNATURE,
              requiredMode = REQUIRED)
          String signature,
      @Schema(
              description = "Id da chave pública no JWKS.",
              example = ExampleValues.KEY_ID,
              requiredMode = REQUIRED)
          String kid) {}

  @Schema(description = "Item da blacklist entregue ao cliente (Proposta).")
  public record BlacklistItem(
      @Schema(
              description = "Id do item.",
              example = ExampleValues.CATALOG_ITEM_ID,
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

  @Schema(description = "Lote de eventos do cliente (T20).")
  public record EventBatchRequest(
      @Schema(description = "Eventos em ordem de sequência. Proposta: até 100 por lote.")
          @NotEmpty
          @Size(max = 100)
          List<@Valid ClientEvent> events) {}

  @Schema(
      description =
          "Evento observado pelo cliente. É um fato observado, não conclusão de fraude (RN-08).")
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
              description = "HMAC encadeado em hex (RNF-21). A forma canônica é da T16 (#12).",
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
                      + " `sessoes/{sessao}/{participante}/{evidencia}.jpg`, em que"
                      + " `{participante}` é o id do usuário participante (Proposta) e"
                      + " `{evidencia}` é este `evidence_id`.",
              example = ExampleValues.EVIDENCE_ID)
          UUID evidenceId,
      @JsonProperty("evidence_sha256")
          @Schema(
              description = "Só no evento de print: SHA-256 do JPEG em hex (RNF-22).",
              example = ExampleValues.EVIDENCE_SHA256)
          @Pattern(regexp = SHA256_HEX)
          String evidenceSha256) {}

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

  @Schema(description = "Conjunto de chaves públicas (RFC 7517). Exemplo sintético.")
  public record JwkSet(@Schema(requiredMode = REQUIRED) List<Jwk> keys) {}

  @Schema(description = "Chave pública. O algoritmo é definido na T15 (Q-07).")
  public record Jwk(
      @Schema(example = "EC", requiredMode = REQUIRED) String kty,
      @Schema(example = "P-256") String crv,
      @Schema(example = ExampleValues.KEY_ID, requiredMode = REQUIRED) String kid,
      @Schema(example = "sig") String use,
      @Schema(example = "ES256") String alg,
      @Schema(example = ExampleValues.JWK_X) String x,
      @Schema(example = ExampleValues.JWK_Y) String y) {}
}
