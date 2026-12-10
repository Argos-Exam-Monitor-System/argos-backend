package br.edu.argos.reports.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.reports.http.dto.SharedSchemas.ReportStatus;
import br.edu.argos.reports.http.dto.SharedSchemas.ReportType;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

/** DTOs de relatórios (T27; SPEC-022, seções 7.2 a 7.4). */
public final class ReportDtos {

  private ReportDtos() {}

  @Schema(description = "Pedido de relatório geral ou individual (RF-45, RF-46).")
  @ParticipationMatchesType
  public record ReportRequest(
      @Schema(description = "Tipo do relatório.", example = "individual") @NotNull ReportType type,
      @JsonProperty("participation_id")
          @Schema(
              description = "Obrigatório no relatório individual (DER-011).",
              example = Examples.PARTICIPATION_ID)
          UUID participationId) {}

  @Schema(
      description =
          "Relatório e estado da geração (RF-47). O PDF é baixado pela API; a chave no MinIO não"
              + " é exposta.")
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record Report(
      @Schema(example = Examples.REPORT_ID, requiredMode = REQUIRED) UUID id,
      @JsonProperty("session_id") @Schema(example = Examples.SESSION_ID, requiredMode = REQUIRED)
          UUID sessionId,
      @JsonProperty("participation_id")
          @Schema(description = "Só no relatório individual.", example = Examples.PARTICIPATION_ID)
          UUID participationId,
      @Schema(example = "individual", requiredMode = REQUIRED) ReportType type,
      @Schema(example = "ready", requiredMode = REQUIRED) ReportStatus status,
      @JsonProperty("requested_by") @Schema(example = Examples.TEACHER_ID, requiredMode = REQUIRED)
          UUID requestedBy,
      @JsonProperty("requested_at")
          @Schema(example = Examples.REPORT_REQUESTED_AT, requiredMode = REQUIRED)
          Instant requestedAt,
      @JsonProperty("processing_started_at") @Schema(example = Examples.REPORT_STARTED_AT)
          Instant processingStartedAt,
      @JsonProperty("generated_at") @Schema(example = Examples.REPORT_GENERATED_AT)
          Instant generatedAt,
      @Schema(description = "Páginas do PDF.", example = "7") Integer pages,
      @Schema(description = "SHA-256 do PDF em hex.", example = Examples.REPORT_SHA256)
          String sha256,
      @Schema(description = "Motivo da falha, quando `failed`.") String error) {}
}
