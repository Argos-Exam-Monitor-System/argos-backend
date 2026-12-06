package br.edu.argos.monitoring.http.controllers;

import br.edu.argos.monitoring.http.dto.EventBatchDtos.EventBatchAccepted;
import br.edu.argos.monitoring.http.dto.EventBatchDtos.EventBatchRequest;
import br.edu.argos.monitoring.http.dto.Examples;
import br.edu.argos.monitoring.http.mappers.EventBatchHttpMapper;
import br.edu.argos.monitoring.usecases.ReceiveEventBatchUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lote de eventos do cliente (T20; SPEC-015, seção 7.2), no lugar do exemplo da T05. As anotações
 * do contrato são as da T05 (SPEC-006), com as mudanças aprovadas na SPEC-015.
 */
@RestController
@Tag(name = "Connections")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class EventBatchController {

  private final ReceiveEventBatchUseCase receive;

  EventBatchController(ReceiveEventBatchUseCase receive) {
    this.receive = receive;
  }

  @PostMapping("/api/v1/connections/{id}/events")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(
      summary = "Enviar um lote de eventos",
      description =
          "Exige token do participante dono da conexão e participação aprovada; senão 401 ou"
              + " 403 e nada é publicado (T20). O lote vai para a fila `api.eventos.processar`, e"
              + " o 202 só é devolvido depois da confirmação do broker. Sem 202, o cliente mantém"
              + " os eventos na fila local e reenvia; o reenvio do mesmo evento não duplica"
              + " (RNF-07). O evento de print traz `evidence_id` e `evidence_sha256`; o arquivo é"
              + " gravado no MinIO com a chave"
              + " `sessoes/{session_id}/{participation_id}/{evidence_id}.jpg`. Eventos ocorridos"
              + " antes do fim e enviados depois são aceitos (CT-095); ocorridos depois do fim,"
              + " 422 (RNF-24). A API confere a cadeia de HMAC e a sequência, reaplica a"
              + " blacklist da versão do evento e registra os indícios como eventos do servidor,"
              + " para análise humana (RF-39, RNF-21).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.PARTICIPANT,
                      parseValue = true)))
  @ApiResponse(responseCode = "202", description = "Lote aceito e publicado.")
  @ApiResponse(
      responseCode = "400",
      description =
          "Lote ou evento inválido: `type` fora do catálogo, `connection_id` diferente da rota,"
              + " `id` ou `sequence` repetidos no lote.")
  @ApiResponse(
      responseCode = "403",
      description =
          "A conexão é de outro participante, a participação está pendente, recusada ou foi"
              + " encerrada sem ter sido aprovada, ou a conexão aguarda a autorização da troca de"
              + " computador (T54).")
  @ApiResponse(responseCode = "404", description = "Conexão inexistente.")
  @ApiResponse(
      responseCode = "409",
      description =
          "Conexão substituída por outra mais recente da mesma participação, ou sessão ainda não"
              + " iniciada.")
  @ApiResponse(
      responseCode = "422",
      description = "Evento ocorrido fora do período da sessão (RNF-24).")
  @ApiResponse(responseCode = "429", description = "Sobrecarga temporária.")
  @ApiResponse(responseCode = "503", description = "Broker indisponível ou sem confirmação.")
  EventBatchAccepted sendEvents(
      @Parameter(description = "Id da conexão.", example = Examples.CONNECTION_ID) @PathVariable
          UUID id,
      @Valid @RequestBody EventBatchRequest request) {
    var violations = EventBatchHttpMapper.violations(id, request);
    if (!violations.isEmpty()) {
      throw MonitoringProblems.withErrors(HttpStatus.BAD_REQUEST, violations);
    }
    return EventBatchHttpMapper.toResponse(
        MonitoringProblems.handle(
            () -> receive.execute(id, EventBatchHttpMapper.toEvents(request))));
  }
}
