package br.edu.argos.support;

import br.edu.argos.contract.common.ExampleValues;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

/**
 * Corpos válidos e sintéticos das nove operações com corpo (SPEC-007, seção 9.3), e o caminho de
 * cada operação com os ids de exemplo da T05.
 */
public final class ExampleRequests {

  /**
   * Horário-limite futuro e dentro das 4 h depois do início (PT-PD-14; SPEC-011), calculado quando
   * a classe é carregada.
   */
  public static final String FUTURE_DEADLINE =
      Instant.now().plus(Duration.ofHours(2)).truncatedTo(ChronoUnit.SECONDS).toString();

  private static final Map<String, String> BODIES =
      Map.of(
          "POST /api/v1/enrollments",
          """
          {"code":"%s","notice_accepted_at":"%s","computer_id_hash":"%s","hostname":"%s",
           "windows_user":"aluno.exemplo","os":"Windows 11",
           "initial_state":{"programs":[],"browser_extensions":[],"vscode_extensions":[],
             "monitors":[],"network":{"interfaces":[]},"proxy":{"enabled":false}}}
          """
              .formatted(
                  ExampleValues.ACCESS_CODE,
                  ExampleValues.NOTICE_ACCEPTED_AT,
                  ExampleValues.COMPUTER_ID_HASH,
                  ExampleValues.HOSTNAME),
          "POST /api/v1/connections/{id}/heartbeat",
          """
          {"last_sequence":41,"blacklist_version":2,"has_credentials":true}
          """,
          "POST /api/v1/connections/{id}/events",
          """
          {"events":[{"id":"%s","connection_id":"%s","sequence":41,"occurred_at":"%s",
            "type":"window_focus_changed","classification":"record","data":{},"hmac":"%s"}]}
          """
              .formatted(
                  ExampleValues.RECORD_EVENT_ID,
                  ExampleParticipations.EVENTS_CONNECTION,
                  // Dentro do período da sessão em andamento de ExampleParticipations (RNF-24).
                  Instant.now().truncatedTo(ChronoUnit.SECONDS),
                  ExampleValues.RECORD_HMAC),
          "POST /api/v1/presets",
          preset(),
          "PUT /api/v1/presets/{id}",
          preset(),
          "POST /api/v1/sessions",
          """
          {"title":"%s","class_group":"%s","deadline":"%s","preset_id":"%s"}
          """
              .formatted(
                  ExampleValues.SESSION_TITLE,
                  ExampleValues.CLASS_GROUP,
                  FUTURE_DEADLINE,
                  ExampleValues.PRESET_ID),
          "PATCH /api/v1/sessions/{id}",
          """
          {"preset_id":"%s"}
          """
              .formatted(ExampleValues.PRESET_ID),
          "PATCH /api/v1/sessions/{id}/deadline",
          """
          {"deadline":"%s"}
          """
              .formatted(FUTURE_DEADLINE),
          "POST /api/v1/sessions/{id}/reports",
          """
          {"type":"general"}
          """);

  private static final Map<String, String> IDS_BY_COLLECTION =
      Map.of(
          "connections", ExampleValues.CONNECTION_ID,
          "presets", ExampleValues.PRESET_ID,
          "sessions", ExampleValues.SESSION_ID,
          "participations", ExampleValues.PARTICIPATION_ID,
          "events", ExampleValues.EVENT_ID,
          "reports", ExampleValues.REPORT_ID,
          "evidence", ExampleValues.EVIDENCE_ID);

  private static final String LEAVE = "/api/v1/participations/{id}/leave";
  private static final String HEARTBEAT = "/api/v1/connections/{id}/heartbeat";
  private static final String EVENTS = "/api/v1/connections/{id}/events";
  private static final String AUTHORIZE =
      "/api/v1/participations/{id}/connections/{connectionId}/authorize";

  private ExampleRequests() {}

  /** Corpo da operação {@code "MÉTODO /caminho"}, ou {@code null} quando ela não tem corpo. */
  public static String body(String operation) {
    return BODIES.get(operation);
  }

  public static boolean hasBody(String operation) {
    return BODIES.containsKey(operation);
  }

  /**
   * Troca {@code {id}} pelo id de exemplo da coleção anterior, e os demais pelo nome. A saída usa a
   * participação aprovada de {@link ExampleParticipations}, porque só ela pode sair (SPEC-013), o
   * heartbeat usa a conexão dela, porque só o dono da conexão o envia (SPEC-014), e o lote de
   * eventos usa a conexão da sessão em andamento, porque o envio exige sessão iniciada (SPEC-015),
   * e a autorização da troca usa a conexão que aguarda, porque só ela é autorizada (SPEC-028).
   */
  public static String path(String template) {
    if (template.equals(LEAVE) || template.equals("/api/v1/participations/{id}/remove")) {
      return template.replace("{id}", ExampleParticipations.APPROVED.toString());
    }
    if (template.equals(HEARTBEAT)) {
      return template.replace("{id}", ExampleParticipations.APPROVED_CONNECTION.toString());
    }
    if (template.equals(EVENTS)) {
      return template.replace("{id}", ExampleParticipations.EVENTS_CONNECTION.toString());
    }
    if (template.equals(AUTHORIZE)) {
      return template
          .replace("{id}", ExampleParticipations.SWITCH.toString())
          .replace("{connectionId}", ExampleParticipations.SWITCH_CONNECTION.toString());
    }
    var segments = template.split("/");
    for (var index = 0; index < segments.length; index++) {
      segments[index] =
          switch (segments[index]) {
            case "{id}" -> IDS_BY_COLLECTION.get(segments[index - 1]);
            case "{connectionId}" -> ExampleValues.CONNECTION_ID;
            case "{participationId}" -> ExampleValues.PARTICIPATION_ID;
            default -> segments[index];
          };
    }
    return String.join("/", segments);
  }

  private static String preset() {
    return """
        {"name":"Programação sem IA","items":[{"catalog_item_id":"%s"}]}
        """
        .formatted(ExampleValues.CATALOG_ITEM_ID);
  }
}
