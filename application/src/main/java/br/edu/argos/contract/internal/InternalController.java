package br.edu.argos.contract.internal;

import br.edu.argos.contract.common.CommonDtos.UserRef;
import br.edu.argos.contract.common.ContractEnums.ClosureType;
import br.edu.argos.contract.common.ContractEnums.EventClassification;
import br.edu.argos.contract.common.ContractEnums.EventOrigin;
import br.edu.argos.contract.common.ContractEnums.EvidenceStatus;
import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.internal.InternalDtos.ParticipantReportData;
import br.edu.argos.contract.internal.InternalDtos.ReportAlert;
import br.edu.argos.contract.internal.InternalDtos.ReportComputer;
import br.edu.argos.contract.internal.InternalDtos.ReportEvidence;
import br.edu.argos.contract.internal.InternalDtos.ReportParticipant;
import br.edu.argos.contract.internal.InternalDtos.ReportSession;
import br.edu.argos.contract.internal.InternalDtos.SessionReportData;
import br.edu.argos.contract.internal.InternalDtos.TimelineEntry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo das rotas internas do Serviço de Relatórios (T51) (SPEC-006). */
@RestController
@ExampleContract
@RequestMapping("/api/v1/internal/sessions/{id}")
@Tag(name = "Internal")
@SecurityRequirement(name = ContractRoles.API_KEY_SCHEME)
class InternalController {

  static final ReportSession SESSION =
      new ReportSession(
          ExampleValues.SESSION,
          ExampleValues.SESSION_TITLE,
          ExampleValues.CLASS_GROUP,
          "Avaliação prática de laços e funções.",
          new UserRef(ExampleValues.TEACHER, ExampleValues.TEACHER_NAME),
          ExampleValues.at(ExampleValues.CREATED_AT),
          ExampleValues.at(ExampleValues.STARTED_AT),
          ExampleValues.at(ExampleValues.ENDED_AT),
          ExampleValues.at(ExampleValues.DEADLINE),
          ClosureType.deadline);

  static final ReportParticipant PARTICIPANT =
      new ReportParticipant(
          ExampleValues.PARTICIPANT,
          ExampleValues.PARTICIPATION,
          ExampleValues.REGISTRATION,
          ExampleValues.PARTICIPANT_NAME,
          ParticipationStatus.ended,
          false,
          ExampleValues.at(ExampleValues.REQUESTED_AT),
          ExampleValues.at(ExampleValues.ENDED_AT),
          List.of(
              new ReportComputer(
                  ExampleValues.COMPUTER,
                  ExampleValues.HOSTNAME,
                  ExampleValues.CONNECTION,
                  ExampleValues.at(ExampleValues.REQUESTED_AT),
                  ExampleValues.at(ExampleValues.ENDED_AT))));

  static final ReportEvidence EVIDENCE =
      new ReportEvidence(
          ExampleValues.EVIDENCE,
          ExampleValues.EVIDENCE_STORAGE_KEY,
          ExampleValues.EVIDENCE_SHA256,
          EvidenceStatus.received);

  static final ReportAlert ALERT =
      new ReportAlert(
          ExampleValues.EVENT,
          ExampleValues.PARTICIPANT,
          ExampleValues.PARTICIPATION,
          ExampleValues.CONNECTION,
          EventOrigin.client,
          "process_started",
          "Programa de IA Exemplo",
          ExampleValues.at(ExampleValues.OCCURRED_AT),
          ExampleValues.at(ExampleValues.REVIEWED_AT),
          ExampleValues.TEACHER,
          EVIDENCE);

  static final List<TimelineEntry> TIMELINE =
      List.of(
          new TimelineEntry(
              ExampleValues.RECORD_EVENT,
              EventOrigin.client,
              "window_focus_changed",
              EventClassification.record,
              null,
              ExampleValues.at(ExampleValues.RECORD_OCCURRED_AT),
              ExampleValues.at(ExampleValues.RECEIVED_AT),
              Map.of("window_title", "Documento sem título"),
              null),
          new TimelineEntry(
              ExampleValues.EVENT,
              EventOrigin.client,
              "process_started",
              EventClassification.alert,
              "Programa de IA Exemplo",
              ExampleValues.at(ExampleValues.OCCURRED_AT),
              ExampleValues.at(ExampleValues.RECEIVED_AT),
              Map.of("name", "iaexemplo.exe"),
              EVIDENCE));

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
    return new SessionReportData(SESSION, List.of(PARTICIPANT), List.of(ALERT));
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
      description = "Sessão inexistente ou participação de outra sessão.")
  ParticipantReportData participantReportData(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id,
      @Parameter(
              description = "Id da participação (Participacoes.id).",
              example = ExampleValues.PARTICIPATION_ID)
          @PathVariable
          UUID participationId) {
    return new ParticipantReportData(SESSION, PARTICIPANT, List.of(ALERT), TIMELINE);
  }
}
