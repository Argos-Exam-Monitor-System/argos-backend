package br.edu.argos.realtime.http.controllers;

import br.edu.argos.realtime.http.dto.EventDtos.EventView;
import br.edu.argos.realtime.http.dto.Examples;
import br.edu.argos.realtime.http.dto.SharedSchemas.EventClassification;
import br.edu.argos.realtime.http.dto.SharedSchemas.Page;
import br.edu.argos.realtime.http.mappers.RealtimeHttpMapper;
import br.edu.argos.realtime.usecases.ListSessionEventsUseCase;
import br.edu.argos.realtime.usecases.ReviewAlertUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Eventos e alertas da sessão e marcação de alerta como analisado (SPEC-018, seções 7.5 e 7.6). A
 * autorização é da matriz da SPEC-007: consulta pelo dono ou coordenador, marcação só pelo dono.
 */
@RestController
@Tag(name = "Events")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class EventController {

  private final ListSessionEventsUseCase list;
  private final ReviewAlertUseCase review;
  private final RealtimeHttpMapper mapper;

  EventController(
      ListSessionEventsUseCase list, ReviewAlertUseCase review, RealtimeHttpMapper mapper) {
    this.list = list;
    this.review = review;
    this.mapper = mapper;
  }

  @GetMapping("/api/v1/sessions/{id}/events")
  @Operation(
      summary = "Listar eventos e alertas da sessão",
      description =
          "Em ordem de recebimento, de ocorrência e de sequência (RNF-08). Professor dono;"
              + " coordenador em modo consulta. `classification=alert` traz os que contam como"
              + " alerta, inclusive a divergência de classificação (RF-39); `reviewed` filtra só"
              + " alertas, analisados ou pendentes; `participation_id` de outra sessão devolve"
              + " página vazia.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Página de eventos.")
  @ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  Page<EventView> listEvents(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id,
      @Parameter(description = "Filtra pela classificação.") @RequestParam(required = false)
          EventClassification classification,
      @Parameter(description = "Filtra pela participação.")
          @RequestParam(name = "participation_id", required = false)
          UUID participationId,
      @Parameter(description = "Filtra alertas analisados ou pendentes.")
          @RequestParam(required = false)
          Boolean reviewed,
      @Parameter(description = "Página, a partir de 0.") @RequestParam(defaultValue = "0") @Min(0)
          int page,
      @Parameter(description = "Tamanho da página.")
          @RequestParam(defaultValue = "50")
          @Min(1)
          @Max(200)
          int size) {
    var query =
        new ListSessionEventsUseCase.Query(
            participationId, mapper.toClassification(classification), reviewed, page, size);
    return mapper.toResponse(RealtimeProblems.handle(() -> list.execute(id, query)));
  }

  @PostMapping("/api/v1/events/{id}/reviewed")
  @Operation(
      summary = "Marcar alerta como analisado",
      description =
          "Só o professor dono e só para alertas, inclusive os gerados pelo servidor e a"
              + " divergência de classificação (RF-44, CT-062). Registra quem e quando e envia o"
              + " alerta atualizado pelo stream. Repetir a marcação devolve a marcação original,"
              + " sem nova mensagem. Vale também com a sessão finalizada.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Alerta marcado como analisado.")
  @ApiResponse(responseCode = "404", description = "Evento inexistente.")
  @ApiResponse(responseCode = "422", description = "O evento é um registro, não alerta.")
  EventView markReviewed(
      @Parameter(description = "Id do evento.", example = Examples.EVENT_ID) @PathVariable
          UUID id) {
    return mapper.toResponse(RealtimeProblems.handle(() -> review.execute(id)));
  }
}
