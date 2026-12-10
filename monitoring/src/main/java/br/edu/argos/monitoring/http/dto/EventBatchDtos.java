package br.edu.argos.monitoring.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.monitoring.http.dto.SharedSchemas.EventClassification;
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

/**
 * DTOs do lote de eventos (SPEC-006, seção 7.8; SPEC-015, seção 7.2), com os nomes do contrato da
 * T05. Mudanças da T20: {@code hmac} opcional (PT-PD-06) e {@code type} validado contra o catálogo
 * de eventos do cliente (API-Q-10).
 */
public final class EventBatchDtos {

  static final String SHA256_HEX = "[0-9a-f]{64}";

  private EventBatchDtos() {}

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
  public record ClientEvent(
      @Schema(
              description =
                  "Id gerado pelo cliente; torna a retransmissão idempotente (RNF-07). Repetido no"
                      + " mesmo lote, 400.",
              example = Examples.EVENT_ID)
          @NotNull
          UUID id,
      @JsonProperty("connection_id")
          @Schema(
              description = "Conexão; igual ao `{id}` da rota, senão 400.",
              example = Examples.CONNECTION_ID)
          @NotNull
          UUID connectionId,
      @Schema(
              description =
                  "Sequência contínua por conexão, começando em 1 (RNF-08). Repetida no mesmo"
                      + " lote, 400. A mesma sequência com outro `id` já gravada não é gravada de"
                      + " novo e gera o alerta do servidor `event_chain_broken`.",
              example = "42")
          @NotNull
          @Positive
          Long sequence,
      @JsonProperty("occurred_at")
          @Schema(
              description =
                  "Horário de ocorrência calculado a partir do `server_time` (RNF-08). Precisa"
                      + " estar entre o início da sessão e o fim da conexão, com tolerância de 5"
                      + " segundos, e não depois do recebimento; senão 422 (RNF-24).",
              example = Examples.OCCURRED_AT)
          @NotNull
          Instant occurredAt,
      @Schema(
              description =
                  "Tipo do evento, do catálogo de eventos do cliente do contrato de eventos e"
                      + " integridade do argos-infra (API-Q-10). Fora dele, 400.",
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
                      + " integridade do argos-infra (decisões T16 e 0412-HMAC). Ausente só nos"
                      + " eventos gerados sem a chave depois de reinício sem rede, com a sequência"
                      + " contínua; a API registra `client_restarted_offline` (PT-PD-06).",
              example = Examples.HMAC)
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
              example = Examples.EVIDENCE_ID)
          UUID evidenceId,
      @JsonProperty("evidence_sha256")
          @Schema(
              description = "Só no evento de print: SHA-256 do JPEG em hex (RNF-22).",
              example = Examples.EVIDENCE_SHA256)
          @Pattern(regexp = SHA256_HEX)
          String evidenceSha256) {

    public ClientEvent {
      data = data == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }
  }

  @Schema(description = "Lote aceito e publicado com confirmação do broker.")
  public record EventBatchAccepted(
      @Schema(
              description = "Quantidade de eventos aceitos.",
              example = "2",
              requiredMode = REQUIRED)
          int accepted,
      @JsonProperty("received_at")
          @Schema(
              description = "Horário de recebimento na API.",
              example = Examples.RECEIVED_AT,
              requiredMode = REQUIRED)
          Instant receivedAt) {}
}
