package br.edu.argos.contract.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.ContractEnums.EventClassification;
import br.edu.argos.contract.common.ContractEnums.EventOrigin;
import br.edu.argos.contract.common.ContractEnums.EvidenceStatus;
import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** DTOs de eventos e alertas para a dashboard (T21). */
public final class EventDtos {

  private EventDtos() {}

  @Schema(
      name = "Event",
      description =
          "Evento ou alerta da sessão. Alertas do servidor ficam na mesma estrutura, com"
              + " `origin = server` e sem sequência (PD-01 do Plano v5.6). Alerta é ocorrência"
              + " para análise humana, não conclusão de fraude (RN-09).")
  public record EventView(
      @Schema(example = ExampleValues.EVENT_ID, requiredMode = REQUIRED) UUID id,
      @JsonProperty("participation_id")
          @Schema(example = ExampleValues.PARTICIPATION_ID, requiredMode = REQUIRED)
          UUID participationId,
      @JsonProperty("connection_id")
          @Schema(example = ExampleValues.CONNECTION_ID, requiredMode = REQUIRED)
          UUID connectionId,
      @Schema(example = "client", requiredMode = REQUIRED) EventOrigin origin,
      @Schema(description = "Ausente nos eventos do servidor.", example = "42") Long sequence,
      @Schema(example = "process_started", requiredMode = REQUIRED) String type,
      @Schema(example = "alert", requiredMode = REQUIRED) EventClassification classification,
      @JsonProperty("blacklist_item") @Schema(example = "Programa de IA Exemplo")
          String blacklistItem,
      @JsonProperty("blacklist_version") @Schema(example = "2") Integer blacklistVersion,
      @Schema(
              description = "Dados observados.",
              example = "{\"name\":\"iaexemplo.exe\"}",
              requiredMode = REQUIRED,
              additionalProperties = Schema.AdditionalPropertiesValue.TRUE)
          Map<String, Object> data,
      @JsonProperty("occurred_at")
          @Schema(example = ExampleValues.OCCURRED_AT, requiredMode = REQUIRED)
          Instant occurredAt,
      @JsonProperty("received_at")
          @Schema(example = ExampleValues.RECEIVED_AT, requiredMode = REQUIRED)
          Instant receivedAt,
      @JsonProperty("classification_divergence")
          @Schema(
              description = "Classificação do cliente diverge da reaplicada pela API (RF-39).",
              example = "false",
              requiredMode = REQUIRED)
          boolean classificationDivergence,
      @Schema(description = "Evidência do alerta, quando houver.") EvidenceRef evidence,
      @JsonProperty("reviewed_at")
          @Schema(description = "Quando foi marcado como analisado (RF-44).")
          Instant reviewedAt,
      @JsonProperty("reviewed_by") @Schema(description = "Quem marcou como analisado.")
          UUID reviewedBy) {

    public EventView {
      data = data == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }
  }

  @Schema(
      description =
          "Evidência associada ao evento. O arquivo é lido em /api/v1/evidence/{id}/content.")
  public record EvidenceRef(
      @Schema(example = ExampleValues.EVIDENCE_ID, requiredMode = REQUIRED) UUID id,
      @Schema(example = "received", requiredMode = REQUIRED) EvidenceStatus status,
      @Schema(example = ExampleValues.EVIDENCE_SHA256, requiredMode = REQUIRED) String sha256) {}
}
