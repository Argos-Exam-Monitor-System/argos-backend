package br.edu.argos.contract.connection;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.CommonDtos.RecognitionRules;
import br.edu.argos.contract.common.ContractEnums.BlacklistCategory;
import br.edu.argos.contract.common.ContractEnums.EventClassification;
import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ContractEnums.SessionStatus;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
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
                  "Token da prova: JWT com chave assimétrica (B6) que o cliente apresenta ao"
                      + " Serviço de Evidências no envio do print. O `kid` do cabeçalho aponta para"
                      + " o JWKS. O payload segue o schema `ProofTokenClaims`: `iss`, `aud`, `jti`,"
                      + " `iat`, `exp`, `session_id`, `participation_id` e `connection_id`; o"
                      + " serviço monta a chave do print com essas claims. `exp` é o horário-limite"
                      + " vigente mais 10 minutos (RN-18). Vem no primeiro heartbeat depois da"
                      + " aprovação ou de um reinício, e de novo quando o horário-limite muda ou a"
                      + " sessão é encerrada (Proposta).",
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
          String kid) {

    public SignedBlacklist {
      items = items == null ? null : Collections.unmodifiableList(new ArrayList<>(items));
    }
  }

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
          List<@Valid ClientEvent> events) {

    public EventBatchRequest {
      events = events == null ? null : Collections.unmodifiableList(new ArrayList<>(events));
    }
  }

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

    public ClientEvent {
      data = data == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }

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
          "Payload do token da prova (JWT). Proposta da revisão de 01/12; o algoritmo de"
              + " assinatura segue em aberto (Q-07). O Serviço de Evidências valida a assinatura"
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
                      + " 10 minutos (RN-18). Se a sessão terminar antes, o heartbeat entrega um"
                      + " token com o fim real mais 10 minutos, e a API ainda confere o prazo ao"
                      + " consumir `api.evidencias.recebidas`, porque um token antigo continua"
                      + " válido até o próprio `exp`.",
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

  @Schema(description = "Conjunto de chaves públicas (RFC 7517). Exemplo sintético.")
  public record JwkSet(@Schema(requiredMode = REQUIRED) List<Jwk> keys) {

    public JwkSet {
      keys = keys == null ? null : Collections.unmodifiableList(new ArrayList<>(keys));
    }
  }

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
