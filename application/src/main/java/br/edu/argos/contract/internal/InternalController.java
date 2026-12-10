package br.edu.argos.contract.internal;

import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.internal.InternalDtos.ParticipantReportData;
import br.edu.argos.contract.internal.InternalDtos.SessionReportData;
import br.edu.argos.reports.api.ReportDataQueries;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

/** Contrato das rotas internas do Serviço de Relatórios (T51) (SPEC-006). */
@RestController
@RequestMapping("/api/v1/internal/sessions/{id}")
@Tag(name = "Internal")
@SecurityRequirement(name = ContractRoles.API_KEY_SCHEME)
class InternalController {

  private final ReportDataQueries reports;
  private final InternalReportMapper mapper;

  InternalController(ReportDataQueries reports, ObjectMapper json) {
    this.reports = reports;
    this.mapper = new InternalReportMapper(json);
  }

  @GetMapping("/report-data")
  @Operation(
      summary = "Dados do relatório geral",
      description =
          "Sessão, participantes com entrada e saída, computadores e alertas com a chave do"
              + " print (T51). Só com a API key do Serviço de Relatórios; o JWT não vale aqui.")
  @ApiResponse(responseCode = "200", description = "Dados da sessão.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  SessionReportData sessionReportData(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id) {
    return reports.session(id).map(mapper::session).orElseThrow(InternalController::notFound);
  }

  @GetMapping("/participations/{participationId}/report-data")
  @Operation(
      summary = "Dados do relatório individual",
      description =
          "Sessão, participante, alertas e linha do tempo do participante (T51). O"
              + " `participationId` é o id da participação (Participacoes.id), o mesmo"
              + " `participation_id` da fila `api.relatorios.gerar` e do relatório (DER:"
              + " Relatorios.participacao_id). Revisão de 01/12; a issue #16 escrevia"
              + " `participants/{participantId}`.")
  @ApiResponse(responseCode = "200", description = "Dados do participante.")
  @ApiResponse(
      responseCode = "404",
      description = "Sessão ou participação inexistente, ou participação de outra sessão.")
  ParticipantReportData participantReportData(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id,
      @Parameter(
              description = "Id da participação (Participacoes.id).",
              example = ExampleValues.PARTICIPATION_ID)
          @PathVariable
          UUID participationId) {
    return reports
        .individual(id, participationId)
        .map(mapper::individual)
        .orElseThrow(InternalController::notFound);
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND);
  }
}
