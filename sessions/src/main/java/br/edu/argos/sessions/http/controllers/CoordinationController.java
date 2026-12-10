package br.edu.argos.sessions.http.controllers;

import br.edu.argos.sessions.http.dto.SessionDtos.Session;
import br.edu.argos.sessions.http.dto.SharedSchemas.Page;
import br.edu.argos.sessions.http.dto.SharedSchemas.SessionStatus;
import br.edu.argos.sessions.http.mappers.SessionHttpMapper;
import br.edu.argos.sessions.ports.SessionFilter;
import br.edu.argos.sessions.usecases.ListAllSessionsUseCase;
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

/**
 * Visão institucional da coordenação (T28; SPEC-023, P-01): todas as sessões, em modo consulta. O
 * papel {@code coordenador} é exigido pela matriz de rotas da SPEC-007 (regra {@code
 * COORDINATION}); as leituras e a condução de cada sessão continuam nas rotas de sessão.
 */
@RestController
@Tag(name = "Coordination")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class CoordinationController {

  private final ListAllSessionsUseCase listAllSessions;

  CoordinationController(ListAllSessionsUseCase listAllSessions) {
    this.listAllSessions = listAllSessions;
  }

  @GetMapping("/api/v1/coordination/sessions")
  @Operation(
      summary = "Consultar todas as sessões",
      description =
          "Todas as sessões, de qualquer professor, inclusive em andamento, em modo consulta"
              + " (RF-49, RN-11, RN-12), das mais recentes para as mais antigas pela data de"
              + " criação. Os filtros se somam. A coordenação lê cada sessão pelas rotas de"
              + " sessão; nenhuma rota de condução aceita o coordenador em sessão de outro"
              + " professor (T28).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.COORDINATOR,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Página de sessões.")
  @ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.")
  Page<Session> listAllSessions(
      @Parameter(description = "Filtra pelo professor responsável (`teacher.id`).")
          @RequestParam(name = "teacher_id", required = false)
          UUID teacherId,
      @Parameter(
              description =
                  "Filtra por trecho do nome do professor, sem diferenciar maiúsculas e minúsculas.")
          @RequestParam(name = "teacher_name", required = false)
          @Size(max = 150)
          String teacherName,
      @Parameter(
              description =
                  "Filtra pela turma: igualdade sem diferenciar maiúsculas e minúsculas e sem os"
                      + " espaços das pontas. Vazio não filtra.")
          @RequestParam(name = "class_group", required = false)
          @Size(max = 100)
          String classGroup,
      @Parameter(description = "Início do período pela data de criação da sessão, inclusivo.")
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @Parameter(
              description =
                  "Fim do período pela data de criação da sessão, exclusivo. Antes de `from`:"
                      + " 400.")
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
    if (from != null && to != null && to.isBefore(from)) {
      throw SessionProblems.periodEndsBeforeStart();
    }
    var filter =
        new SessionFilter(
            teacherId, teacherName, classGroup, from, to, SessionHttpMapper.toStatus(status));
    return SessionHttpMapper.toPage(listAllSessions.execute(filter, page, size));
  }
}
