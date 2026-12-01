package br.edu.argos.contract.report;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.ContractEnums.ReportStatus;
import br.edu.argos.contract.common.ContractEnums.ReportType;
import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

/** DTOs de relatórios (T27). */
public final class ReportDtos {

  private ReportDtos() {}

  @Schema(description = "Pedido de relatório geral ou individual (RF-45, RF-46).")
  public record ReportRequest(
      @Schema(description = "Tipo do relatório.", example = "individual") @NotNull ReportType type,
      @JsonProperty("participation_id")
          @Schema(
              description = "Obrigatório no relatório individual (DER-011).",
              example = ExampleValues.PARTICIPATION_ID)
          UUID participationId) {

    @AssertTrue(message = "participation_id é obrigatório no relatório individual")
    @Schema(hidden = true)
    boolean isParticipationInformedWhenIndividual() {
      return type != ReportType.individual || participationId != null;
    }
  }

  @Schema(
      description =
          "Relatório e estado da geração (RF-47). O PDF é baixado pela API; a chave no MinIO não"
              + " é exposta.")
  public record Report(
      @Schema(example = ExampleValues.REPORT_ID, requiredMode = REQUIRED) UUID id,
      @JsonProperty("session_id")
          @Schema(example = ExampleValues.SESSION_ID, requiredMode = REQUIRED)
          UUID sessionId,
      @JsonProperty("participation_id")
          @Schema(
              description = "Só no relatório individual.",
              example = ExampleValues.PARTICIPATION_ID)
          UUID participationId,
      @Schema(example = "individual", requiredMode = REQUIRED) ReportType type,
      @Schema(example = "ready", requiredMode = REQUIRED) ReportStatus status,
      @JsonProperty("requested_by")
          @Schema(example = ExampleValues.TEACHER_ID, requiredMode = REQUIRED)
          UUID requestedBy,
      @JsonProperty("requested_at")
          @Schema(example = ExampleValues.REPORT_REQUESTED_AT, requiredMode = REQUIRED)
          Instant requestedAt,
      @JsonProperty("processing_started_at") @Schema(example = ExampleValues.REPORT_STARTED_AT)
          Instant processingStartedAt,
      @JsonProperty("generated_at") @Schema(example = ExampleValues.REPORT_GENERATED_AT)
          Instant generatedAt,
      @Schema(description = "Páginas do PDF.", example = "7") Integer pages,
      @Schema(description = "SHA-256 do PDF em hex.", example = ExampleValues.REPORT_SHA256)
          String sha256,
      @Schema(description = "Motivo da falha, quando `failed`.") String error) {}
}
