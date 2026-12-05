package br.edu.argos.contract.coordination;

import br.edu.argos.contract.common.CommonDtos.Page;
import br.edu.argos.contract.common.CommonDtos.UserRef;
import br.edu.argos.contract.common.ContractEnums.SessionStatus;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.session.SessionDtos.Session;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo da consulta institucional (T28) (SPEC-006). */
@RestController
@ExampleContract
@Tag(name = "Coordination")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class CoordinationController {

  /** Sessão de exemplo da T05; a visão institucional real é da T28. */
  static final Session SESSION =
      new Session(
          ExampleValues.SESSION,
          ExampleValues.SESSION_TITLE,
          ExampleValues.CLASS_GROUP,
          "Avaliação prática de laços e funções.",
          ExampleValues.at(ExampleValues.DEADLINE),
          ExampleValues.PRESET,
          SessionStatus.in_progress,
          null,
          1,
          new UserRef(ExampleValues.TEACHER, ExampleValues.TEACHER_NAME),
          ExampleValues.at(ExampleValues.CREATED_AT),
          ExampleValues.at(ExampleValues.CODE_GENERATED_AT),
          ExampleValues.at(ExampleValues.STARTED_AT),
          null);

  @GetMapping("/api/v1/coordination/sessions")
  @Operation(
      summary = "Consultar todas as sessões",
      description =
          "Todas as sessões, de qualquer professor, inclusive em andamento, em modo consulta"
              + " (RF-49, RN-11, RN-12). Nenhuma escrita é aceita pela coordenação (T28).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.COORDINATOR,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Página de sessões.")
  @ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.")
  Page<Session> listAllSessions(
      @Parameter(description = "Filtra pelo professor responsável.")
          @RequestParam(name = "teacher_id", required = false)
          UUID teacherId,
      @Parameter(description = "Filtra pela turma.")
          @RequestParam(name = "class_group", required = false)
          @Size(max = 100)
          String classGroup,
      @Parameter(description = "Início do período (data de criação da sessão, Proposta).")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @Parameter(description = "Fim do período (data de criação da sessão, Proposta).")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to,
      @Parameter(description = "Filtra pelo estado.") @RequestParam(required = false)
          SessionStatus status,
      @Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0)
          int page,
      @Parameter(description = "Tamanho da página.")
          @RequestParam(defaultValue = "50")
          @Min(1)
          @Max(200)
          int size) {
    return Page.single(SESSION);
  }
}
