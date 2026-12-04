package br.edu.argos.contract.stream;

import br.edu.argos.contract.common.CommonDtos.ParticipantRef;
import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ContractEnums.ReportStatus;
import br.edu.argos.contract.common.ContractEnums.ReportType;
import br.edu.argos.contract.common.ContractEnums.SessionStatus;
import br.edu.argos.contract.common.ContractRoles;
import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.event.EventController;
import br.edu.argos.contract.event.EventDtos.EventView;
import br.edu.argos.contract.stream.StreamDtos.ParticipantChange;
import br.edu.argos.contract.stream.StreamDtos.ParticipantMessage;
import br.edu.argos.contract.stream.StreamDtos.ReportMessage;
import br.edu.argos.contract.stream.StreamDtos.SessionChange;
import br.edu.argos.contract.stream.StreamDtos.SessionMessage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Contrato de exemplo do stream da sessão (T21) (SPEC-006). Envia uma mensagem de cada tipo e
 * encerra; o stream real, com keep-alive, é da T21.
 */
@RestController
@ExampleContract
@Tag(name = "Stream")
@SecurityRequirement(name = ContractRoles.BEARER_SCHEME)
class StreamController {

  static final ParticipantMessage PARTICIPANT =
      new ParticipantMessage(
          ParticipantChange.approved,
          ExampleValues.PARTICIPATION,
          ExampleValues.CONNECTION,
          new ParticipantRef(
              ExampleValues.PARTICIPANT,
              ExampleValues.REGISTRATION,
              ExampleValues.PARTICIPANT_NAME),
          ParticipationStatus.approved,
          ExampleValues.at(ExampleValues.APPROVED_AT));

  static final SessionMessage SESSION =
      new SessionMessage(
          SessionChange.deadline_changed,
          ExampleValues.SESSION,
          SessionStatus.in_progress,
          Instant.parse("2026-12-03T15:30:00Z"),
          ExampleValues.at(ExampleValues.SERVER_TIME));

  static final ReportMessage REPORT =
      new ReportMessage(
          ExampleValues.REPORT,
          ExampleValues.SESSION,
          ExampleValues.PARTICIPATION,
          ReportType.individual,
          ReportStatus.ready,
          ExampleValues.at(ExampleValues.REPORT_GENERATED_AT));

  private static final String PARTICIPANT_EXAMPLE =
      "event: participante\nid: "
          + ExampleValues.STREAM_MESSAGE_ID
          + "\ndata: {\"kind\":\"approved\",\"participation_id\":\""
          + ExampleValues.PARTICIPATION_ID
          + "\",\"connection_id\":\""
          + ExampleValues.CONNECTION_ID
          + "\",\"participant\":{\"id\":\""
          + ExampleValues.PARTICIPANT_ID
          + "\",\"registration\":\""
          + ExampleValues.REGISTRATION
          + "\",\"name\":\""
          + ExampleValues.PARTICIPANT_NAME
          + "\"},\"status\":\"approved\",\"occurred_at\":\""
          + ExampleValues.APPROVED_AT
          + "\"}\n\n";

  private static final String EVENT_EXAMPLE =
      "event: evento\nid: "
          + ExampleValues.STREAM_MESSAGE_ID
          + "\ndata: {\"id\":\""
          + ExampleValues.RECORD_EVENT_ID
          + "\",\"participation_id\":\""
          + ExampleValues.PARTICIPATION_ID
          + "\",\"connection_id\":\""
          + ExampleValues.CONNECTION_ID
          + "\",\"origin\":\"client\",\"sequence\":41,\"type\":\"window_focus_changed\","
          + "\"classification\":\"record\",\"blacklist_version\":2,"
          + "\"data\":{\"window_title\":\"Documento sem título\"},\"occurred_at\":\""
          + ExampleValues.RECORD_OCCURRED_AT
          + "\",\"received_at\":\""
          + ExampleValues.RECEIVED_AT
          + "\",\"classification_divergence\":false}\n\n";

  private static final String ALERT_EXAMPLE =
      "event: alerta\nid: "
          + ExampleValues.STREAM_MESSAGE_ID
          + "\ndata: {\"id\":\""
          + ExampleValues.EVENT_ID
          + "\",\"participation_id\":\""
          + ExampleValues.PARTICIPATION_ID
          + "\",\"connection_id\":\""
          + ExampleValues.CONNECTION_ID
          + "\",\"origin\":\"client\",\"sequence\":42,\"type\":\"process_started\","
          + "\"classification\":\"alert\",\"blacklist_item\":\"Programa de IA Exemplo\","
          + "\"blacklist_version\":2,\"data\":{\"name\":\"iaexemplo.exe\"},\"occurred_at\":\""
          + ExampleValues.OCCURRED_AT
          + "\",\"received_at\":\""
          + ExampleValues.RECEIVED_AT
          + "\",\"classification_divergence\":false,\"evidence\":{\"id\":\""
          + ExampleValues.EVIDENCE_ID
          + "\",\"status\":\"pending\",\"sha256\":\""
          + ExampleValues.EVIDENCE_SHA256
          + "\"}}\n\n";

  private static final String SESSION_EXAMPLE =
      "event: sessao\nid: "
          + ExampleValues.STREAM_MESSAGE_ID
          + "\ndata: {\"kind\":\"deadline_changed\",\"session_id\":\""
          + ExampleValues.SESSION_ID
          + "\",\"status\":\"in_progress\",\"deadline\":\"2026-12-03T15:30:00Z\","
          + "\"occurred_at\":\""
          + ExampleValues.SERVER_TIME
          + "\"}\n\n";

  private static final String REPORT_EXAMPLE =
      "event: relatorio\nid: "
          + ExampleValues.STREAM_MESSAGE_ID
          + "\ndata: {\"report_id\":\""
          + ExampleValues.REPORT_ID
          + "\",\"session_id\":\""
          + ExampleValues.SESSION_ID
          + "\",\"participation_id\":\""
          + ExampleValues.PARTICIPATION_ID
          + "\",\"type\":\"individual\",\"status\":\"ready\",\"occurred_at\":\""
          + ExampleValues.REPORT_GENERATED_AT
          + "\"}\n\n";

  @GetMapping(value = "/api/v1/sessions/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  @Operation(
      summary = "Acompanhar a sessão em tempo real (SSE)",
      description =
          "Stream `text/event-stream` autenticado pelo Bearer; professor dono e coordenador em"
              + " modo consulta (T21). Cada mensagem tem as linhas `event:`, `id:` (Proposta) e"
              + " `data:` com JSON. Tipos (Issue #18): `participante` (pedido, aprovado,"
              + " conectado, desconectado), `evento` (registro aceito), `alerta` (alerta criado"
              + " ou marcado como analisado), `sessao` (horário-limite, código, encerrada) e"
              + " `relatorio` (mudança de estado). A cada 15 segundos chega a linha de"
              + " comentário `: keep-alive`. `evento` e `alerta` usam o schema `Event`."
              + "\n\n**Autenticação:** o token vai no header `Authorization: Bearer`, nunca na"
              + " URL, onde acabaria em logs e no histórico. O `EventSource` nativo do navegador"
              + " não envia esse header; a dashboard usa `fetch` com o header, por exemplo com"
              + " a biblioteca `@microsoft/fetch-event-source` (revisão de 02/12).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractRoles.EXTENSION,
                      value = ContractRoles.DASHBOARD,
                      parseValue = true)))
  @ApiResponse(
      responseCode = "200",
      description = "Stream aberto.",
      content =
          @Content(
              mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
              schema =
                  @Schema(
                      description = "O `data:` de cada mensagem é um destes objetos.",
                      oneOf = {
                        ParticipantMessage.class,
                        EventView.class,
                        SessionMessage.class,
                        ReportMessage.class
                      }),
              examples = {
                @ExampleObject(name = "participante", value = PARTICIPANT_EXAMPLE),
                @ExampleObject(name = "evento", value = EVENT_EXAMPLE),
                @ExampleObject(name = "alerta", value = ALERT_EXAMPLE),
                @ExampleObject(name = "sessao", value = SESSION_EXAMPLE),
                @ExampleObject(name = "relatorio", value = REPORT_EXAMPLE),
                @ExampleObject(name = "keep-alive", value = ": keep-alive\n\n")
              }))
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  SseEmitter streamSession(
      @Parameter(description = "Id da sessão.", example = ExampleValues.SESSION_ID) @PathVariable
          UUID id) {
    var emitter = new SseEmitter();
    try {
      send(emitter, "participante", PARTICIPANT);
      send(emitter, "evento", EventController.RECORD);
      send(emitter, "alerta", EventController.ALERT);
      send(emitter, "sessao", SESSION);
      send(emitter, "relatorio", REPORT);
      emitter.complete();
    } catch (IOException exception) {
      emitter.completeWithError(exception);
    }
    return emitter;
  }

  private static void send(SseEmitter emitter, String name, Object data) throws IOException {
    emitter.send(
        SseEmitter.event()
            .name(name)
            .id(ExampleValues.STREAM_MESSAGE_ID)
            .data(data, MediaType.APPLICATION_JSON));
  }
}
