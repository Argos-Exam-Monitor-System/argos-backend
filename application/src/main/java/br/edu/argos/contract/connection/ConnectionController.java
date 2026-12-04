package br.edu.argos.contract.connection;

import br.edu.argos.contract.common.CommonDtos.RecognitionRules;
import br.edu.argos.contract.common.ContractEnums.BlacklistCategory;
import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ContractEnums.SessionStatus;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.connection.ConnectionDtos.BlacklistItem;
import br.edu.argos.contract.connection.ConnectionDtos.BlacklistItemSource;
import br.edu.argos.contract.connection.ConnectionDtos.EventBatchAccepted;
import br.edu.argos.contract.connection.ConnectionDtos.EventBatchRequest;
import br.edu.argos.contract.connection.ConnectionDtos.HeartbeatRequest;
import br.edu.argos.contract.connection.ConnectionDtos.HeartbeatResponse;
import br.edu.argos.contract.connection.ConnectionDtos.SignedBlacklist;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Contrato de exemplo do heartbeat (T15) e do lote de eventos (T20) (SPEC-006). */
@RestController
@ExampleContract
@RequestMapping("/api/v1/connections")
@Tag(name = "Connections")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class ConnectionController {

  static final HeartbeatResponse HEARTBEAT =
      new HeartbeatResponse(
          SessionStatus.in_progress,
          ParticipationStatus.approved,
          ExampleValues.at(ExampleValues.DEADLINE),
          ExampleValues.at(ExampleValues.SERVER_TIME),
          2,
          new SignedBlacklist(
              2,
              List.of(
                  new BlacklistItem(
                      ExampleValues.CATALOG_ITEM,
                      "Programa de IA Exemplo",
                      BlacklistCategory.program,
                      BlacklistItemSource.catalog,
                      new RecognitionRules(
                          null,
                          List.of("iaexemplo.exe"),
                          List.of("Fornecedor Exemplo"),
                          null,
                          null,
                          null,
                          null,
                          null)),
                  new BlacklistItem(
                      ExampleValues.FREE_ITEM,
                      "ia.exemplo.invalid",
                      BlacklistCategory.site,
                      BlacklistItemSource.free,
                      new RecognitionRules(
                          null, null, null, null, List.of("ia.exemplo.invalid"), null, null, null)),
                  new BlacklistItem(
                      ExampleValues.SIGNAL_ITEM,
                      "Monitor adicional",
                      BlacklistCategory.general_signal,
                      BlacklistItemSource.catalog,
                      new RecognitionRules(null, null, null, null, null, null, null, null))),
              ExampleValues.BLACKLIST_SIGNATURE,
              ExampleValues.KEY_ID),
          ExampleValues.PROOF_TOKEN,
          ExampleValues.HMAC_KEY);

  static final EventBatchAccepted ACCEPTED =
      new EventBatchAccepted(2, ExampleValues.at(ExampleValues.RECEIVED_AT));

  @PostMapping("/{id}/heartbeat")
  @Operation(
      summary = "Enviar o sinal de presença da conexão",
      description =
          "Enviado a cada 3 a 5 segundos (RNF-31). Sem heartbeat por 15 segundos, o participante"
              + " fica desconectado e a API gera um alerta (T15). Só o dono da conexão chama"
              + " esta rota. O monitoramento só ocorre com a sessão em andamento (RN-06).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.PARTICIPANT,
                      parseValue = true)))
  @ApiResponse(responseCode = "200", description = "Estado atual da sessão e da participação.")
  @ApiResponse(responseCode = "400", description = "Corpo inválido.")
  @ApiResponse(responseCode = "404", description = "Conexão inexistente.")
  @ApiResponse(
      responseCode = "409",
      description = "Proposta: conexão encerrada ou substituída por troca de computador.")
  HeartbeatResponse heartbeat(
      @Parameter(description = "Id da conexão.", example = ExampleValues.CONNECTION_ID)
          @PathVariable
          UUID id,
      @Valid @RequestBody HeartbeatRequest request) {
    return HEARTBEAT;
  }

  @PostMapping("/{id}/events")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(
      summary = "Enviar um lote de eventos",
      description =
          "Exige token do participante dono da conexão e participação aprovada; senão 401 ou"
              + " 403 e nada é publicado (T20). O lote vai para a fila `api.eventos.processar`, e"
              + " o 202 só é devolvido depois da confirmação do broker. Sem 202, o cliente mantém"
              + " os eventos na fila local e reenvia. O evento de print traz `evidence_id` e"
              + " `evidence_sha256`; o arquivo é gravado no MinIO com a chave"
              + " `sessoes/{session_id}/{participation_id}/{evidence_id}.jpg`. Eventos ocorridos antes do"
              + " fim e enviados depois são aceitos (CT-095).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.PARTICIPANT,
                      parseValue = true)))
  @ApiResponse(responseCode = "202", description = "Lote aceito e publicado.")
  @ApiResponse(responseCode = "400", description = "Lote ou evento inválido.")
  @ApiResponse(responseCode = "404", description = "Conexão inexistente.")
  @ApiResponse(
      responseCode = "409",
      description = "Proposta: conexão encerrada ou substituída por troca de computador.")
  @ApiResponse(responseCode = "429", description = "Sobrecarga temporária.")
  @ApiResponse(responseCode = "503", description = "Broker indisponível ou sem confirmação.")
  EventBatchAccepted sendEvents(
      @Parameter(description = "Id da conexão.", example = ExampleValues.CONNECTION_ID)
          @PathVariable
          UUID id,
      @Valid @RequestBody EventBatchRequest request) {
    return ACCEPTED;
  }
}
