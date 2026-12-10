package br.edu.argos.realtime.http.controllers;

import br.edu.argos.realtime.http.dto.EventDtos.EventView;
import br.edu.argos.realtime.http.dto.Examples;
import br.edu.argos.realtime.http.dto.StreamDtos.ParticipantMessage;
import br.edu.argos.realtime.http.dto.StreamDtos.ReportMessage;
import br.edu.argos.realtime.http.dto.StreamDtos.SessionMessage;
import br.edu.argos.realtime.http.stream.SessionStreamHub;
import br.edu.argos.realtime.usecases.OpenStreamUseCase;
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
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Stream SSE da sessão (SPEC-018, seção 7.2). A autorização (dono ou coordenador) é da matriz da
 * SPEC-007; o token vem só no header (API-R-01).
 */
@RestController
@Tag(name = "Stream")
@SecurityRequirement(name = ContractDocs.BEARER_SCHEME)
class StreamController {

  /** Desliga o buffer de qualquer Nginx no caminho, além do INF-I3 (Q-13). */
  static final String NO_PROXY_BUFFERING = "X-Accel-Buffering";

  private final OpenStreamUseCase open;
  private final SessionStreamHub hub;

  StreamController(OpenStreamUseCase open, SessionStreamHub hub) {
    this.open = open;
    this.hub = hub;
  }

  private static final String PARTICIPANT_EXAMPLE =
      "event: participante\nid: "
          + Examples.STREAM_MESSAGE_ID
          + "\ndata: {\"kind\":\"approved\",\"participation_id\":\""
          + Examples.PARTICIPATION_ID
          + "\",\"connection_id\":\""
          + Examples.CONNECTION_ID
          + "\",\"participant\":{\"id\":\""
          + Examples.PARTICIPANT_ID
          + "\",\"registration\":\""
          + Examples.REGISTRATION
          + "\",\"name\":\""
          + Examples.PARTICIPANT_NAME
          + "\"},\"status\":\"approved\",\"occurred_at\":\""
          + Examples.APPROVED_AT
          + "\"}\n\n";

  private static final String EVENT_EXAMPLE =
      "event: evento\nid: "
          + Examples.STREAM_MESSAGE_ID
          + "\ndata: {\"id\":\""
          + Examples.RECORD_EVENT_ID
          + "\",\"participation_id\":\""
          + Examples.PARTICIPATION_ID
          + "\",\"connection_id\":\""
          + Examples.CONNECTION_ID
          + "\",\"origin\":\"client\",\"sequence\":41,\"type\":\"window_focus_changed\","
          + "\"classification\":\"record\",\"blacklist_version\":2,"
          + "\"data\":{\"window_title\":\"Documento sem título\"},\"occurred_at\":\""
          + Examples.RECORD_OCCURRED_AT
          + "\",\"received_at\":\""
          + Examples.RECEIVED_AT
          + "\",\"classification_divergence\":false}\n\n";

  private static final String ALERT_EXAMPLE =
      "event: alerta\nid: "
          + Examples.STREAM_MESSAGE_ID
          + "\ndata: {\"id\":\""
          + Examples.EVENT_ID
          + "\",\"participation_id\":\""
          + Examples.PARTICIPATION_ID
          + "\",\"connection_id\":\""
          + Examples.CONNECTION_ID
          + "\",\"origin\":\"client\",\"sequence\":42,\"type\":\"process_started\","
          + "\"classification\":\"alert\",\"blacklist_item\":\"Programa de IA Exemplo\","
          + "\"blacklist_version\":2,\"data\":{\"name\":\"iaexemplo.exe\"},\"occurred_at\":\""
          + Examples.OCCURRED_AT
          + "\",\"received_at\":\""
          + Examples.RECEIVED_AT
          + "\",\"classification_divergence\":false,\"evidence\":{\"id\":\""
          + Examples.EVIDENCE_ID
          + "\",\"status\":\"pending\",\"sha256\":\""
          + Examples.EVIDENCE_SHA256
          + "\"}}\n\n";

  private static final String SESSION_EXAMPLE =
      "event: sessao\nid: "
          + Examples.STREAM_MESSAGE_ID
          + "\ndata: {\"kind\":\"deadline_changed\",\"session_id\":\""
          + Examples.SESSION_ID
          + "\",\"status\":\"in_progress\",\"deadline\":\"2026-12-03T15:30:00Z\","
          + "\"occurred_at\":\""
          + Examples.SERVER_TIME
          + "\"}\n\n";

  private static final String REPORT_EXAMPLE =
      "event: relatorio\nid: "
          + Examples.STREAM_MESSAGE_ID
          + "\ndata: {\"report_id\":\""
          + Examples.REPORT_ID
          + "\",\"session_id\":\""
          + Examples.SESSION_ID
          + "\",\"participation_id\":\""
          + Examples.PARTICIPATION_ID
          + "\",\"type\":\"individual\",\"status\":\"ready\",\"occurred_at\":\""
          + Examples.REPORT_GENERATED_AT
          + "\"}\n\n";

  @GetMapping(value = "/api/v1/sessions/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  @Operation(
      summary = "Acompanhar a sessão em tempo real (SSE)",
      description =
          "Stream `text/event-stream` autenticado pelo Bearer; professor dono e coordenador em"
              + " modo consulta (RF-41, RF-42, RF-49), em qualquer estado da sessão. Cada"
              + " mensagem tem as linhas `event:`, `id:` (UUID da mensagem) e `data:` com JSON."
              + " Tipos (Issue #18): `participante` (pedido, aprovado, recusado, conectado,"
              + " desconectado e saída voluntária com `kind: left`), `evento` (registro"
              + " gravado), `alerta` (alerta criado ou marcado como analisado; inclui a"
              + " divergência de classificação e os alertas do servidor), `sessao` (início,"
              + " horário-limite, código sem o valor, encerrada) e `relatorio` (mudança de"
              + " estado, enviada a partir da T27). Ao abrir chega o comentário `: connected`, e"
              + " a cada 15 segundos `: keep-alive`. `evento` e `alerta` usam o schema `Event`."
              + "\n\n**Sem reenvio:** `Last-Event-ID` é ignorado. Ao abrir ou reabrir o stream,"
              + " a dashboard carrega o estado em `GET /sessions/{id}/participations` e"
              + " `GET /sessions/{id}/events`. O stream termina quando o access token usado para"
              + " abri-lo expira; a dashboard reabre com o token renovado."
              + "\n\n**Autenticação:** o token vai no header `Authorization: Bearer`, nunca na"
              + " URL, onde acabaria em logs e no histórico. O `EventSource` nativo do navegador"
              + " não envia esse header; a dashboard usa `fetch` com o header, por exemplo com"
              + " a biblioteca `@microsoft/fetch-event-source` (revisão de 02/12).",
      extensions =
          @Extension(
              properties =
                  @ExtensionProperty(
                      name = ContractDocs.ROLES_EXTENSION,
                      value = ContractDocs.DASHBOARD,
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
                @ExampleObject(name = "connected", value = ": connected\n\n"),
                @ExampleObject(name = "keep-alive", value = ": keep-alive\n\n")
              }))
  @ApiResponse(responseCode = "404", description = "Sessão inexistente.")
  ResponseEntity<SseEmitter> streamSession(
      @Parameter(description = "Id da sessão.", example = Examples.SESSION_ID) @PathVariable
          UUID id) {
    var expiresAt = RealtimeProblems.handle(() -> open.execute(id));
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noCache())
        .header(NO_PROXY_BUFFERING, "no")
        .contentType(MediaType.TEXT_EVENT_STREAM)
        .body(hub.open(id, expiresAt));
  }
}
