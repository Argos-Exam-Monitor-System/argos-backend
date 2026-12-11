package br.edu.argos.participation.http.controllers;

import br.edu.argos.participation.http.dto.Examples;
import br.edu.argos.participation.http.dto.ParticipationDtos.Participation;
import br.edu.argos.participation.http.dto.ParticipationDtos.ParticipationConnection;
import br.edu.argos.participation.http.mappers.ParticipationHttpMapper;
import br.edu.argos.participation.usecases.ApproveParticipationUseCase;
import br.edu.argos.participation.usecases.AuthorizeConnectionUseCase;
import br.edu.argos.participation.usecases.LeaveParticipationUseCase;
import br.edu.argos.participation.usecases.ListParticipationsUseCase;
import br.edu.argos.participation.usecases.RejectParticipationUseCase;
import br.edu.argos.participation.usecases.RemoveParticipationUseCase;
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

/**
 * Conferência de participantes e saída voluntária (T14; SPEC-013). As anotações do contrato são as
 * da T05 (SPEC-006); o acesso por papel e dono é da SPEC-007. A troca de computador é da T54
 * (SPEC-028).
 */
@RestController
@Tag(name = "Participations")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class ParticipationController {

  private final ListParticipationsUseCase listParticipations;
  private final ApproveParticipationUseCase approve;
  private final RejectParticipationUseCase reject;
  private final LeaveParticipationUseCase leave;
  private final RemoveParticipationUseCase remove;
  private final AuthorizeConnectionUseCase authorizeConnection;
  private final ParticipationHttpMapper mapper;

  ParticipationController(
      ListParticipationsUseCase listParticipations,
      ApproveParticipationUseCase approve,
      RejectParticipationUseCase reject,
      LeaveParticipationUseCase leave,
      RemoveParticipationUseCase remove,
      AuthorizeConnectionUseCase authorizeConnection,
      ParticipationHttpMapper mapper) {
    this.listParticipations = listParticipations;
    this.approve = approve;
    this.reject = reject;
    this.leave = leave;
    this.remove = remove;
    this.authorizeConnection = authorizeConnection;
    this.mapper = mapper;
  }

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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Participações da sessão.")
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  List<Participation> listParticipations(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id) {
    return ParticipationProblems.handle(() -> listParticipations.execute(id)).stream()
        .map(mapper::toResponse)
        .toList();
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Participação aprovada.")
  @ApiResponse(responseCode = "404", description = "Participação inexistente.")
  @ApiResponse(responseCode = "409", description = "A participação não está pendente.")
  Participation approveParticipation(
      @Parameter(description = "Id da participação.", example = Examples.PARTICIPATION_ID)
          @PathVariable
          UUID id) {
    return mapper.toResponse(ParticipationProblems.handle(() -> approve.execute(id)));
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Participação recusada.")
  @ApiResponse(responseCode = "404", description = "Participação inexistente.")
  @ApiResponse(responseCode = "409", description = "A participação não está pendente.")
  Participation rejectParticipation(
      @Parameter(description = "Id da participação.", example = Examples.PARTICIPATION_ID)
          @PathVariable
          UUID id) {
    return mapper.toResponse(ParticipationProblems.handle(() -> reject.execute(id)));
  }

  @PostMapping("/api/v1/participations/{id}/remove")
  @Operation(
      summary = "Retirar participante da sessão",
      description =
          "Só o professor dono. Encerra a participação aprovada e todas as conexões abertas,"
              + " preserva o histórico e registra participant_removed com o professor responsável."
              + " O aluno pode pedir ingresso novamente, sujeito a nova aprovação (SPEC-029).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Participação encerrada, no estado ended.")
  @ApiResponse(responseCode = "404", description = "Participação inexistente.")
  @ApiResponse(
      responseCode = "409",
      description = "A participação não está aprovada ou a sessão já está finalizada.")
  Participation removeParticipation(
      @Parameter(description = "Id da participação.", example = Examples.PARTICIPATION_ID)
          @PathVariable
          UUID id) {
    return mapper.toResponse(ParticipationProblems.handle(() -> remove.execute(id)));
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
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.PARTICIPANT,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Participação encerrada, no estado `ended`.")
  @ApiResponse(responseCode = "403", description = "A participação é de outro participante.")
  @ApiResponse(responseCode = "404", description = "Participação inexistente.")
  @ApiResponse(
      responseCode = "409",
      description = "A participação não está aprovada ou já está encerrada.")
  Participation leaveSession(
      @Parameter(description = "Id da participação.", example = Examples.PARTICIPATION_ID)
          @PathVariable
          UUID id) {
    return mapper.toResponse(ParticipationProblems.handle(() -> leave.execute(id)));
  }

  @PostMapping("/api/v1/participations/{id}/connections/{connectionId}/authorize")
  @Operation(
      summary = "Autorizar a troca de computador",
      description =
          "Só o professor dono (RN-22). Autoriza a conexão criada pelo pedido de ingresso do"
              + " participante já aprovado em outro computador (API-Q-04): a conexão antiga é"
              + " encerrada, a nova passa a ser monitorada na mesma participação, com histórico"
              + " único (RF-23), e fica o evento do servidor `computer_switch_authorized`.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Conexão autorizada.")
  @ApiResponse(
      responseCode = "404",
      description = "Participação inexistente, ou conexão inexistente ou de outra participação.")
  @ApiResponse(
      responseCode = "409",
      description =
          "A conexão não aguarda autorização (é a conexão em uso ou já foi encerrada), a"
              + " participação não está aprovada ou a sessão já está finalizada.")
  ParticipationConnection authorizeConnection(
      @Parameter(description = "Id da participação.", example = Examples.PARTICIPATION_ID)
          @PathVariable
          UUID id,
      @Parameter(description = "Id da nova conexão.", example = Examples.CONNECTION_ID)
          @PathVariable
          UUID connectionId) {
    return mapper.toResponse(
        ParticipationProblems.handle(() -> authorizeConnection.execute(id, connectionId)));
  }
}
