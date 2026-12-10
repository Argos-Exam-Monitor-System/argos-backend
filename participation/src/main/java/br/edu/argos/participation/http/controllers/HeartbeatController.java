package br.edu.argos.participation.http.controllers;

import br.edu.argos.participation.http.dto.Examples;
import br.edu.argos.participation.http.dto.HeartbeatDtos.HeartbeatRequest;
import br.edu.argos.participation.http.dto.HeartbeatDtos.HeartbeatResponse;
import br.edu.argos.participation.http.mappers.HeartbeatHttpMapper;
import br.edu.argos.participation.usecases.HeartbeatUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Heartbeat da conexão (T15; SPEC-014). As anotações do contrato são as da T05 (SPEC-006); o lote
 * de eventos continua no exemplo da T05 até a T20.
 */
@RestController
@Tag(name = "Connections")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class HeartbeatController {

  private final HeartbeatUseCase heartbeat;

  HeartbeatController(HeartbeatUseCase heartbeat) {
    this.heartbeat = heartbeat;
  }

  @PostMapping("/api/v1/connections/{id}/heartbeat")
  @Operation(
      summary = "Enviar o sinal de presença da conexão",
      description =
          "Enviado a cada 3 a 5 segundos (RNF-31). Sem heartbeat por 15 segundos, o participante"
              + " fica desconectado e a API gera um alerta (T15). Só o dono da conexão chama"
              + " esta rota. O monitoramento só ocorre com a sessão em andamento (RN-06). Numa"
              + " conexão encerrada que ainda é a mais recente da participação (recusa, saída ou"
              + " fim da sessão), a resposta traz o estado, sem credenciais. A conexão que aguarda"
              + " a autorização da troca de computador (T54) recebe `participation_status`"
              + " `pending` e nenhuma credencial até o professor autorizar.",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.PARTICIPANT,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Estado atual da sessão e da participação.")
  @ApiResponse(responseCode = "400", description = "Corpo inválido.")
  @ApiResponse(responseCode = "403", description = "A conexão é de outro participante.")
  @ApiResponse(responseCode = "404", description = "Conexão inexistente.")
  @ApiResponse(
      responseCode = "409",
      description =
          "Conexão substituída por outra da mesma participação: pedido em outro computador ou"
              + " troca de computador autorizada.")
  HeartbeatResponse heartbeat(
      @Parameter(description = "Id da conexão.", example = Examples.CONNECTION_ID) @PathVariable
          UUID id,
      @Valid @RequestBody HeartbeatRequest request) {
    return HeartbeatHttpMapper.toResponse(
        ParticipationProblems.handle(
            () -> heartbeat.execute(id, HeartbeatHttpMapper.toCommand(request))));
  }
}
