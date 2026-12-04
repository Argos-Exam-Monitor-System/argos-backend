package br.edu.argos.contract.participation;

import br.edu.argos.contract.common.CommonDtos.ParticipantRef;
import br.edu.argos.contract.common.ContractEnums.ConnectionStatus;
import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.enrollment.EnrollmentDtos.BrowserExtensionInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.InitialState;
import br.edu.argos.contract.enrollment.EnrollmentDtos.MonitorInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.NetworkInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.NetworkInterfaceInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.ProgramInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.ProxyInfo;
import br.edu.argos.contract.enrollment.EnrollmentDtos.VsCodeExtensionInfo;
import br.edu.argos.contract.participation.ParticipationDtos.ComputerRef;
import br.edu.argos.contract.participation.ParticipationDtos.Participation;
import br.edu.argos.contract.participation.ParticipationDtos.ParticipationConnection;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo da conferência de participantes (T14 e T54) (SPEC-006). */
@RestController
@ExampleContract
@Tag(name = "Participations")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class ParticipationController {

  static final InitialState INITIAL_STATE =
      new InitialState(
          List.of(
              new ProgramInfo(
                  "Code.exe",
                  "C:\\Program Files\\Microsoft VS Code\\Code.exe",
                  "Code.exe",
                  "Microsoft Corporation")),
          List.of(
              new BrowserExtensionInfo(
                  "chrome", "aaaabbbbccccddddeeeeffffgggghhhh", "Extensão Exemplo")),
          List.of(new VsCodeExtensionInfo("publisher.extensao-exemplo", "Extensão Exemplo")),
          List.of(new MonitorInfo("DISPLAY1", true, 1920, 1080)),
          new NetworkInfo(List.of(new NetworkInterfaceInfo("Ethernet", "ethernet", true))),
          new ProxyInfo(false, null, null));

  static final ParticipationConnection CONNECTION =
      new ParticipationConnection(
          ExampleValues.CONNECTION,
          new ComputerRef(ExampleValues.COMPUTER, ExampleValues.HOSTNAME),
          "Windows 11 Pro 23H2",
          ExampleValues.REGISTRATION,
          false,
          ConnectionStatus.online,
          ExampleValues.at(ExampleValues.REQUESTED_AT),
          ExampleValues.at(ExampleValues.SERVER_TIME),
          42,
          null,
          INITIAL_STATE);

  /** Participação encerrada pela saída voluntária (PD-05 do Plano v5.6). */
  static final Participation LEFT_PARTICIPATION =
      new Participation(
          ExampleValues.PARTICIPATION,
          ExampleValues.SESSION,
          new ParticipantRef(
              ExampleValues.PARTICIPANT,
              ExampleValues.REGISTRATION,
              ExampleValues.PARTICIPANT_NAME),
          ParticipationStatus.ended,
          false,
          ExampleValues.at(ExampleValues.NOTICE_ACCEPTED_AT),
          ExampleValues.at(ExampleValues.REQUESTED_AT),
          ExampleValues.TEACHER,
          ExampleValues.at(ExampleValues.APPROVED_AT),
          List.of());

  static final Participation PARTICIPATION =
      new Participation(
          ExampleValues.PARTICIPATION,
          ExampleValues.SESSION,
          new ParticipantRef(
              ExampleValues.PARTICIPANT,
              ExampleValues.REGISTRATION,
              ExampleValues.PARTICIPANT_NAME),
          ParticipationStatus.approved,
          false,
          ExampleValues.at(ExampleValues.NOTICE_ACCEPTED_AT),
          ExampleValues.at(ExampleValues.REQUESTED_AT),
          ExampleValues.TEACHER,
          ExampleValues.at(ExampleValues.APPROVED_AT),
          List.of(CONNECTION));

  @GetMapping("/api/v1/sessions/{id}/participations")
  @Operation(
      summary = "Listar as participações da sessão",
      description =
          "Pedidos e participantes com computador e situação inicial (RF-20, RF-41). Professor"
              + " dono; coordenador em modo consulta.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Participações da sessão.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  List<Participation> listParticipations(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id) {
    return List.of(PARTICIPATION);
  }

  @PostMapping("/api/v1/participations/{id}/approve")
  @Operation(
      summary = "Aprovar a participação",
      description =
          "Só o professor dono, inclusive depois do início (RF-21, RN-22). O monitoramento"
              + " começa se a sessão estiver em andamento.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Participação aprovada.")
  @ApiResponse(responseCode = "404", description = "Participação inexistente.")
  @ApiResponse(responseCode = "409", description = "A participação não está pendente.")
  Participation approveParticipation(
      @Parameter(description = "Id da participação.", example = ExampleValues.PARTICIPATION_ID)
          @PathVariable
          UUID id) {
    return PARTICIPATION;
  }

  @PostMapping("/api/v1/participations/{id}/reject")
  @Operation(
      summary = "Recusar a participação",
      description =
          "Só o professor dono (RF-21). O participante pode pedir de novo, e a mesma"
              + " participação volta a `pending` (PD-09 do Plano v5.6).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Participação recusada.")
  @ApiResponse(responseCode = "404", description = "Participação inexistente.")
  @ApiResponse(responseCode = "409", description = "A participação não está pendente.")
  Participation rejectParticipation(
      @Parameter(description = "Id da participação.", example = ExampleValues.PARTICIPATION_ID)
          @PathVariable
          UUID id) {
    return PARTICIPATION;
  }

  @PostMapping("/api/v1/participations/{id}/leave")
  @Operation(
      summary = "Sair da sessão antes do fim",
      description =
          "Chamada pelo cliente do próprio participante, com token de participante (PD-05 do"
              + " Plano v5.6). A API encerra a participação e a conexão sem alerta de"
              + " desconexão, registra o evento do servidor `participant_left` e avisa a"
              + " dashboard pelo SSE `participante`, com `kind: left`. Para voltar, o aluno"
              + " pede ingresso de novo. Encerrar a participação é da T14, e o aviso pelo SSE,"
              + " da T21.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.PARTICIPANT,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Participação encerrada, no estado `ended`.")
  @ApiResponse(responseCode = "403", description = "A participação é de outro participante.")
  @ApiResponse(responseCode = "404", description = "Participação inexistente.")
  @ApiResponse(
      responseCode = "409",
      description = "A participação não está aprovada ou já está encerrada.")
  Participation leaveSession(
      @Parameter(description = "Id da participação.", example = ExampleValues.PARTICIPATION_ID)
          @PathVariable
          UUID id) {
    return LEFT_PARTICIPATION;
  }

  @PostMapping("/api/v1/participations/{id}/connections/{connectionId}/authorize")
  @Operation(
      summary = "Autorizar a troca de computador",
      description =
          "Só o professor dono. A nova conexão entra na mesma participação, com histórico único"
              + " (RF-23, RN-22, T54). Rota Proposta; como o cliente novo pede a troca está em"
              + " aberto (Q-04).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Conexão autorizada.")
  @ApiResponse(responseCode = "404", description = "Participação ou conexão inexistente.")
  @ApiResponse(responseCode = "409", description = "A conexão não aguarda autorização.")
  ParticipationConnection authorizeConnection(
      @Parameter(description = "Id da participação.", example = ExampleValues.PARTICIPATION_ID)
          @PathVariable
          UUID id,
      @Parameter(description = "Id da nova conexão.", example = ExampleValues.CONNECTION_ID)
          @PathVariable
          UUID connectionId) {
    return CONNECTION;
  }
}
