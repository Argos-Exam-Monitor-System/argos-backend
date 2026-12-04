package br.edu.argos.contract.event;

import br.edu.argos.contract.common.CommonDtos.Page;
import br.edu.argos.contract.common.ContractEnums.EventClassification;
import br.edu.argos.contract.common.ContractEnums.EventOrigin;
import br.edu.argos.contract.common.ContractEnums.EvidenceStatus;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.event.EventDtos.EventView;
import br.edu.argos.contract.event.EventDtos.EvidenceRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo de eventos e alertas da sessão (T21) (SPEC-006). */
@RestController
@ExampleContract
@Tag(name = "Events")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
public class EventController {

  /** Alerta de exemplo, também usado pelo stream. */
  public static final EventView ALERT =
      new EventView(
          ExampleValues.EVENT,
          ExampleValues.PARTICIPATION,
          ExampleValues.CONNECTION,
          EventOrigin.client,
          42L,
          "process_started",
          EventClassification.alert,
          "Programa de IA Exemplo",
          2,
          Map.of("name", "iaexemplo.exe"),
          ExampleValues.at(ExampleValues.OCCURRED_AT),
          ExampleValues.at(ExampleValues.RECEIVED_AT),
          false,
          new EvidenceRef(
              ExampleValues.EVIDENCE, EvidenceStatus.received, ExampleValues.EVIDENCE_SHA256),
          null,
          null);

  /** Registro de exemplo, também usado pelo stream. */
  public static final EventView RECORD =
      new EventView(
          ExampleValues.RECORD_EVENT,
          ExampleValues.PARTICIPATION,
          ExampleValues.CONNECTION,
          EventOrigin.client,
          41L,
          "window_focus_changed",
          EventClassification.record,
          null,
          2,
          Map.of("window_title", "Documento sem título"),
          ExampleValues.at(ExampleValues.RECORD_OCCURRED_AT),
          ExampleValues.at(ExampleValues.RECEIVED_AT),
          false,
          null,
          null,
          null);

  static final EventView REVIEWED_ALERT =
      new EventView(
          ALERT.id(),
          ALERT.participationId(),
          ALERT.connectionId(),
          ALERT.origin(),
          ALERT.sequence(),
          ALERT.type(),
          ALERT.classification(),
          ALERT.blacklistItem(),
          ALERT.blacklistVersion(),
          ALERT.data(),
          ALERT.occurredAt(),
          ALERT.receivedAt(),
          ALERT.classificationDivergence(),
          ALERT.evidence(),
          ExampleValues.at(ExampleValues.REVIEWED_AT),
          ExampleValues.TEACHER);

  @GetMapping("/api/v1/sessions/{id}/events")
  @Operation(
      summary = "Listar eventos e alertas da sessão",
      description =
          "Ordenados pela sequência e pelo horário (RNF-08). Professor dono; coordenador em modo"
              + " consulta. Filtros: Proposta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Página de eventos.")
  @ApiResponse(responseCode = "400", description = "Filtro ou paginação inválidos.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  Page<EventView> listEvents(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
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
    return Page.single(ALERT);
  }

  @PostMapping("/api/v1/events/{id}/reviewed")
  @Operation(
      summary = "Marcar alerta como analisado",
      description =
          "Só o professor dono e só para alertas, inclusive os gerados pelo servidor (RF-44,"
              + " CT-062). Registra quem e quando e envia o alerta atualizado pelo stream."
              + " Proposta: repetir a marcação devolve a marcação original.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Alerta marcado como analisado.")
  @ApiResponse(responseCode = "404", description = "Evento inexistente.")
  @ApiResponse(responseCode = "422", description = "Proposta: o evento é um registro, não alerta.")
  EventView markReviewed(
      @Parameter(description = "Id do evento.", example = ExampleValues.EVENT_ID) @PathVariable
          UUID id) {
    return REVIEWED_ALERT;
  }
}
