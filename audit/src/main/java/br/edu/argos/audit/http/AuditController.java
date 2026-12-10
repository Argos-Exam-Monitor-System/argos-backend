package br.edu.argos.audit.http;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.audit.http.AuditDtos.Page;
import br.edu.argos.audit.usecases.AuditFilter;
import br.edu.argos.audit.usecases.ListAuditUseCase;
import com.fasterxml.jackson.annotation.JsonInclude;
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
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consulta institucional da trilha real (T52; SPEC-027). */
@RestController
@Tag(name = "Audit")
@SecurityRequirement(name = "bearer-jwt")
class AuditController {

  private final ListAuditUseCase listAudit;

  AuditController(ListAuditUseCase listAudit) {
    this.listAudit = listAudit;
  }

  @Schema(description = "Registro da trilha de auditoria (DER: Auditoria; T52).")
  record AuditEntry(
      @Schema(example = "ad170000-0000-4000-8000-000000000001", requiredMode = REQUIRED) UUID id,
      @JsonProperty("user_id")
          @Schema(
              description = "Quem fez a ação.",
              example = "ad170000-0000-4000-8000-000000000002")
          UUID userId,
      @JsonProperty("user_name")
          @JsonInclude(JsonInclude.Include.NON_NULL)
          @Schema(
              description = "Nome cadastrado do autor do registro.",
              example = "Docente de demonstração")
          String userName,
      @JsonProperty("user_registration")
          @JsonInclude(JsonInclude.Include.NON_NULL)
          @Schema(description = "Matrícula cadastrada do autor do registro.", example = "90000001")
          String userRegistration,
      @JsonProperty("session_id") @Schema(example = "ad170000-0000-4000-8000-000000000003")
          UUID sessionId,
      @JsonProperty("session_title")
          @JsonInclude(JsonInclude.Include.NON_NULL)
          @Schema(
              description = "Título atual da sessão em registros de sessão ou relatório.",
              example = "Prova 2 · Redes I")
          String sessionTitle,
      @Schema(
              description = "Ação. O catálogo de ações é da T52.",
              example = "participation.approved",
              requiredMode = REQUIRED)
          String action,
      @Schema(description = "Entidade afetada.", example = "participation", requiredMode = REQUIRED)
          String entity,
      @JsonProperty("entity_id") @Schema(example = "ad170000-0000-4000-8000-000000000004")
          UUID entityId,
      @Schema(
              description = "Detalhes da ação.",
              example =
                  "{\"late_entry\":false,\"connection_id\":\"ad170000-0000-4000-8000-000000000005\"}",
              additionalProperties = Schema.AdditionalPropertiesValue.TRUE)
          Map<String, Object> details,
      @JsonProperty("occurred_at")
          @Schema(example = "2026-12-05T12:00:00Z", requiredMode = REQUIRED)
          Instant occurredAt) {}

  @GetMapping("/api/v1/audit")
  @Operation(
      summary = "Consultar a trilha de auditoria",
      description =
          "Quem, o quê, quando e em qual sessão (T52, RNF-10). Só a coordenação. "
              + "Filtros combinados por AND; período inclusivo. Ordem occurred_at DESC, id DESC.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = "x-argos-roles",
                      value = "[\"coordenador\"]",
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
      @Parameter(description = "Trecho literal do título da sessão, sem distinção de caixa.")
          @RequestParam(name = "session_title", required = false)
          @Size(max = 200)
          String sessionTitle,
      @Parameter(description = "Trecho literal do nome do autor, sem distinção de caixa.")
          @RequestParam(name = "user_name", required = false)
          @Size(max = 150)
          String userName,
      @Parameter(description = "Filtra pela ação.")
          @RequestParam(required = false)
          @Size(min = 1, max = 80)
          String action,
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
    if (action != null && action.isBlank()) {
      throw invalid("action", "não deve estar em branco");
    }
    if (from != null && to != null && from.isAfter(to)) {
      throw invalid("to", "deve ser maior ou igual a from");
    }
    if ((long) page * size > Integer.MAX_VALUE) {
      throw invalid("page", "deslocamento de página muito grande");
    }
    var result =
        listAudit.execute(
            new AuditFilter(sessionId, userId, sessionTitle, userName, action, from, to),
            page,
            size);
    return new Page<>(
        result.getContent().stream().map(AuditController::entry).toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  private static AuditEntry entry(ListAuditUseCase.Entry row) {
    var event = row.event();
    var author = row.author();
    return new AuditEntry(
        event.id(),
        event.userId(),
        author == null ? null : author.name(),
        author == null ? null : author.registration(),
        event.sessionId(),
        row.sessionTitle(),
        event.action(),
        event.entity(),
        event.entityId(),
        event.detailsAsMap(),
        event.occurredAt());
  }

  private static ErrorResponseException invalid(String field, String message) {
    var problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
    problem.setProperty("errors", List.of(Map.of("field", field, "message", message)));
    return new ErrorResponseException(HttpStatus.BAD_REQUEST, problem, null);
  }
}
