package br.edu.argos.contract.audit;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.CommonDtos.Page;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo da trilha de auditoria (T52) (SPEC-006). */
@RestController
@ExampleContract
@Tag(name = "Audit")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class AuditController {

  static final AuditEntry ENTRY =
      new AuditEntry(
          ExampleValues.AUDIT_ENTRY,
          ExampleValues.TEACHER,
          ExampleValues.SESSION,
          "participation.approved",
          "participation",
          ExampleValues.PARTICIPATION,
          Map.of("previous_status", "pending"),
          ExampleValues.at(ExampleValues.APPROVED_AT));

  @Schema(description = "Registro da trilha de auditoria (DER: Auditoria; T52).")
  record AuditEntry(
      @Schema(example = ExampleValues.AUDIT_ENTRY_ID, requiredMode = REQUIRED) UUID id,
      @JsonProperty("user_id")
          @Schema(description = "Quem fez a ação.", example = ExampleValues.TEACHER_ID)
          UUID userId,
      @JsonProperty("session_id") @Schema(example = ExampleValues.SESSION_ID) UUID sessionId,
      @Schema(
              description = "Ação. O catálogo de ações é da T52.",
              example = "participation.approved",
              requiredMode = REQUIRED)
          String action,
      @Schema(description = "Entidade afetada.", example = "participation", requiredMode = REQUIRED)
          String entity,
      @JsonProperty("entity_id") @Schema(example = ExampleValues.PARTICIPATION_ID) UUID entityId,
      @Schema(
              description = "Detalhes da ação.",
              example = "{\"previous_status\":\"pending\"}",
              additionalProperties = Schema.AdditionalPropertiesValue.TRUE)
          Map<String, Object> details,
      @JsonProperty("occurred_at")
          @Schema(example = ExampleValues.APPROVED_AT, requiredMode = REQUIRED)
          Instant occurredAt) {}

  @GetMapping("/api/v1/audit")
  @Operation(
      summary = "Consultar a trilha de auditoria",
      description =
          "Quem, o quê, quando e em qual sessão (T52, RNF-10). Só a coordenação. Filtros:"
              + " Proposta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.COORDINATOR,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Página de registros.")
  @ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.")
  Page<AuditEntry> listAudit(
      @Parameter(description = "Filtra pela sessão.")
          @RequestParam(name = "session_id", required = false)
          UUID sessionId,
      @Parameter(description = "Filtra pelo usuário.")
          @RequestParam(name = "user_id", required = false)
          UUID userId,
      @Parameter(description = "Filtra pela ação.") @RequestParam(required = false) String action,
      @Parameter(description = "Início do período.")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @Parameter(description = "Fim do período.")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to,
      @Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0)
          int page,
      @Parameter(description = "Tamanho da página.")
          @RequestParam(defaultValue = "50")
          @Min(1)
          @Max(200)
          int size) {
    return Page.single(ENTRY);
  }
}
