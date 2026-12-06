package br.edu.argos.monitoring.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.EventBatch;
import br.edu.argos.monitoring.domain.EventClassification;
import br.edu.argos.monitoring.messaging.EventBatchMessages.UnreadableMessageException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Mensagem de {@code api.eventos.processar} (SPEC-015, seção 7.4). Dados sintéticos. */
class EventBatchMessagesTest {

  private static final UUID CONNECTION = UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f");

  @Test
  void keepsEveryFieldOfTheEventsAndTheDataAsSent() {
    var print =
        new ClientEvent(
            UUID.fromString("1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d"),
            CONNECTION,
            2,
            Instant.parse("2026-12-03T13:05:03.123456Z"),
            "process_started",
            EventClassification.ALERT,
            "Programa de IA Exemplo",
            2,
            Map.of("name", "iaexemplo.exe", "pid", 4321, "ratio", 1.5),
            "9b8a7f6e5d4c3b2a19087f6e5d4c3b2a19087f6e5d4c3b2a19087f6e5d4c3b2a",
            UUID.fromString("6c5b4a39-2817-4f06-9e5d-4c3b2a190807"),
            "a3f1c9e7b5d3f1a9c7e5b3d1f9a7c5e3b1d9f7a5c3e1b9d7f5a3c1e9b7d5f3a1");
    var unsigned =
        new ClientEvent(
            UUID.fromString("0f1e2d3c-4b5a-4968-8776-655443322110"),
            CONNECTION,
            3,
            Instant.parse("2026-12-03T13:05:04Z"),
            "window_focus_changed",
            EventClassification.RECORD,
            null,
            null,
            Map.of(),
            null,
            null,
            null);
    var batch =
        new EventBatch(CONNECTION, Instant.parse("2026-12-03T13:05:05Z"), List.of(print, unsigned));

    var body = EventBatchMessages.write(batch);

    assertThat(EventBatchMessages.read(body)).isEqualTo(batch);
    var json = JsonMapper.builder().build().readTree(body);
    assertThat(json.path("connection_id").asString()).isEqualTo(CONNECTION.toString());
    assertThat(json.path("events").get(0).path("evidence_sha256").isString()).isTrue();
    assertThat(json.path("events").get(1).has("hmac")).isFalse();
  }

  @Test
  void eventDataKeepsItsSnapshotBeforePublishing() {
    var data = new LinkedHashMap<String, Object>();
    data.put("name", "exemplo.exe");
    data.put("optional", null);
    var event =
        new ClientEvent(
            UUID.randomUUID(),
            CONNECTION,
            1,
            Instant.parse("2026-12-03T13:05:03Z"),
            "process_started",
            EventClassification.RECORD,
            null,
            null,
            data,
            null,
            null,
            null);

    data.clear();

    assertThat(event.data()).containsEntry("name", "exemplo.exe").containsEntry("optional", null);
    assertThat(event.hmacInput().data()).containsKey("name").containsKey("optional");
    assertThatThrownBy(() -> event.data().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void unreadableMessagesFailWithoutTheirContent() {
    assertThatThrownBy(() -> EventBatchMessages.read("{".getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(UnreadableMessageException.class)
        .hasMessage("Mensagem ilegível.")
        .hasNoCause();
    assertThatThrownBy(
            () ->
                EventBatchMessages.read(
                    ("{\"connection_id\":\"" + CONNECTION + "\",\"received_at\":\"x\"}")
                        .getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(UnreadableMessageException.class);
    assertThatThrownBy(
            () ->
                EventBatchMessages.read(
                    ("{\"connection_id\":\""
                            + CONNECTION
                            + "\",\"received_at\":\"2026-12-03T13:05:05Z\",\"events\":[]}")
                        .getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(UnreadableMessageException.class);
  }
}
