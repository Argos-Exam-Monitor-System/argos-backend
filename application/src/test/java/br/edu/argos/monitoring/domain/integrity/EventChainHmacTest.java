package br.edu.argos.monitoring.domain.integrity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.monitoring.domain.integrity.EventHmacInput.Classification;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Forma canônica do HMAC encadeado (decisões {@code T16}, {@code 0412-HMAC} e {@code
 * 0412-classification}; SPEC-012). Os HMACs esperados foram calculados fora do Java, com o {@code
 * hmac} da biblioteca padrão do Python. Dados sintéticos.
 */
class EventChainHmacTest {

  /** Base64 de {@code exemplo-de-chave-hmac-32-bytes!!}, a mesma chave de exemplo do OpenAPI. */
  private static final String KEY = "ZXhlbXBsby1kZS1jaGF2ZS1obWFjLTMyLWJ5dGVzISE=";

  private static final String PREVIOUS =
      "3f7a9c1e5b2d4f6081a3c5e7f9b1d3f5a7c9e1b3d5f7a9c1e3b5d7f9a1c3e5f7";
  private static final UUID CONNECTION = UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f");
  private static final String EVIDENCE_SHA256 =
      "a3f1c9e7b5d3f1a9c7e5b3d1f9a7c5e3b1d9f7a5c3e1b9d7f5a3c1e9b7d5f3a1";

  private static final EventHmacInput ALERT =
      new EventHmacInput(
          UUID.fromString("1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d"),
          CONNECTION,
          2L,
          Instant.parse("2026-12-03T13:05:03Z"),
          "process_started",
          Classification.ALERT,
          "Programa de IA Exemplo",
          2,
          Map.of("original_name", "iaexemplo.exe", "name", "iaexemplo.exe"),
          UUID.fromString("6c5b4a39-2817-4f06-9e5d-4c3b2a190807"),
          EVIDENCE_SHA256);

  private static final EventHmacInput RECORD =
      new EventHmacInput(
          UUID.fromString("0f1e2d3c-4b5a-4968-8776-655443322110"),
          CONNECTION,
          1L,
          Instant.parse("2026-12-03T13:04:58Z"),
          "window_focus_changed",
          Classification.RECORD,
          null,
          2,
          Map.of("title", "Prova 1 — Programação"),
          null,
          null);

  @Test
  void joinsTheTwelveFieldsInTheContractOrder() {
    var message = EventChainHmac.canonicalMessage(PREVIOUS, ALERT);

    assertThat(message)
        .isEqualTo(
            String.join(
                "\n",
                PREVIOUS,
                "1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d",
                "7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f",
                "2",
                "2026-12-03T13:05:03Z",
                "process_started",
                "alert",
                "Programa de IA Exemplo",
                "2",
                "{\"name\":\"iaexemplo.exe\",\"original_name\":\"iaexemplo.exe\"}",
                "6c5b4a39-2817-4f06-9e5d-4c3b2a190807",
                EVIDENCE_SHA256));
    assertThat(message.chars().filter(character -> character == '\n')).hasSize(11);
  }

  @Test
  void computesTheHmacSha256InLowercaseHex() {
    assertThat(EventChainHmac.compute(KEY, PREVIOUS, ALERT))
        .isEqualTo("c7a113d804e2bcc4d36b995ca4be4ac98cff0bd16e4cf0a963a33a5be67e72b0");
  }

  @Test
  void firstEventChainsFromSixtyFourZerosAndAbsentFieldsAreEmpty() {
    assertThat(EventChainHmac.GENESIS).isEqualTo("0".repeat(64));
    assertThat(EventChainHmac.canonicalMessage(EventChainHmac.GENESIS, RECORD))
        .isEqualTo(
            String.join(
                "\n",
                "0".repeat(64),
                "0f1e2d3c-4b5a-4968-8776-655443322110",
                "7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f",
                "1",
                "2026-12-03T13:04:58Z",
                "window_focus_changed",
                "record",
                "",
                "2",
                "{\"title\":\"Prova 1 — Programação\"}",
                "",
                ""));
    // Mensagem com caracteres fora do ASCII: confere a codificação em UTF-8.
    assertThat(EventChainHmac.compute(KEY, EventChainHmac.GENESIS, RECORD))
        .isEqualTo("81fcf9cd0d3acb710ef1c07869392f7fa0f42cb39c8150b96415ad5aa666cf4e");
  }

  @Test
  void everyAbsentFieldBecomesEmptyText() {
    var empty =
        new EventHmacInput(null, null, null, null, null, null, null, null, null, null, null);

    assertThat(EventChainHmac.canonicalMessage(EventChainHmac.GENESIS, empty))
        .isEqualTo("0".repeat(64) + "\n".repeat(11));
  }

  @Test
  void emptyDataIsAnEmptyObjectAndAbsentDataIsEmptyText() {
    assertThat(fieldsOf(copy(RECORD, Map.of())).get(9)).isEqualTo("{}");
    assertThat(fieldsOf(copy(RECORD, null)).get(9)).isEmpty();
  }

  @Test
  void classificationUsesTheJsonValues() {
    assertThat(Classification.RECORD.jsonValue()).isEqualTo("record");
    assertThat(Classification.ALERT.jsonValue()).isEqualTo("alert");
    assertThat(fieldsOf(RECORD).get(6)).isEqualTo("record");
    assertThat(fieldsOf(ALERT).get(6)).isEqualTo("alert");
  }

  @Test
  void occurredAtIsUtcWithZAndWithoutFraction() {
    var withMillis = Instant.parse("2026-12-03T13:05:03.999Z");
    var withOffset = OffsetDateTime.parse("2026-12-03T10:05:03.5-03:00").toInstant();

    assertThat(fieldsOf(withOccurredAt(withMillis)).get(4)).isEqualTo("2026-12-03T13:05:03Z");
    assertThat(fieldsOf(withOccurredAt(withOffset)).get(4)).isEqualTo("2026-12-03T13:05:03Z");
  }

  @Test
  void changingAnyFieldChangesTheHmac() {
    var original = EventChainHmac.compute(KEY, PREVIOUS, ALERT);
    List<UnaryOperator<EventHmacInput>> changes =
        List.of(
            e ->
                new EventHmacInput(
                    UUID.randomUUID(),
                    e.connectionId(),
                    e.sequence(),
                    e.occurredAt(),
                    e.type(),
                    e.classification(),
                    e.blacklistItem(),
                    e.blacklistVersion(),
                    e.data(),
                    e.evidenceId(),
                    e.evidenceSha256()),
            e ->
                new EventHmacInput(
                    e.id(),
                    UUID.randomUUID(),
                    e.sequence(),
                    e.occurredAt(),
                    e.type(),
                    e.classification(),
                    e.blacklistItem(),
                    e.blacklistVersion(),
                    e.data(),
                    e.evidenceId(),
                    e.evidenceSha256()),
            e ->
                new EventHmacInput(
                    e.id(),
                    e.connectionId(),
                    3L,
                    e.occurredAt(),
                    e.type(),
                    e.classification(),
                    e.blacklistItem(),
                    e.blacklistVersion(),
                    e.data(),
                    e.evidenceId(),
                    e.evidenceSha256()),
            e ->
                new EventHmacInput(
                    e.id(),
                    e.connectionId(),
                    e.sequence(),
                    e.occurredAt().plusSeconds(1),
                    e.type(),
                    e.classification(),
                    e.blacklistItem(),
                    e.blacklistVersion(),
                    e.data(),
                    e.evidenceId(),
                    e.evidenceSha256()),
            e ->
                new EventHmacInput(
                    e.id(),
                    e.connectionId(),
                    e.sequence(),
                    e.occurredAt(),
                    "process_ended",
                    e.classification(),
                    e.blacklistItem(),
                    e.blacklistVersion(),
                    e.data(),
                    e.evidenceId(),
                    e.evidenceSha256()),
            e ->
                new EventHmacInput(
                    e.id(),
                    e.connectionId(),
                    e.sequence(),
                    e.occurredAt(),
                    e.type(),
                    Classification.RECORD,
                    e.blacklistItem(),
                    e.blacklistVersion(),
                    e.data(),
                    e.evidenceId(),
                    e.evidenceSha256()),
            e ->
                new EventHmacInput(
                    e.id(),
                    e.connectionId(),
                    e.sequence(),
                    e.occurredAt(),
                    e.type(),
                    e.classification(),
                    "Outro item",
                    e.blacklistVersion(),
                    e.data(),
                    e.evidenceId(),
                    e.evidenceSha256()),
            e ->
                new EventHmacInput(
                    e.id(),
                    e.connectionId(),
                    e.sequence(),
                    e.occurredAt(),
                    e.type(),
                    e.classification(),
                    e.blacklistItem(),
                    3,
                    e.data(),
                    e.evidenceId(),
                    e.evidenceSha256()),
            e -> copy(e, Map.of("name", "outro.exe", "original_name", "iaexemplo.exe")),
            e ->
                new EventHmacInput(
                    e.id(),
                    e.connectionId(),
                    e.sequence(),
                    e.occurredAt(),
                    e.type(),
                    e.classification(),
                    e.blacklistItem(),
                    e.blacklistVersion(),
                    e.data(),
                    UUID.randomUUID(),
                    e.evidenceSha256()),
            e ->
                new EventHmacInput(
                    e.id(),
                    e.connectionId(),
                    e.sequence(),
                    e.occurredAt(),
                    e.type(),
                    e.classification(),
                    e.blacklistItem(),
                    e.blacklistVersion(),
                    e.data(),
                    e.evidenceId(),
                    "0".repeat(64)));

    for (var change : changes) {
      assertThat(EventChainHmac.compute(KEY, PREVIOUS, change.apply(ALERT))).isNotEqualTo(original);
    }
    assertThat(EventChainHmac.compute(KEY, EventChainHmac.GENESIS, ALERT)).isNotEqualTo(original);
  }

  @Test
  void changingAnEventBreaksTheNextLinkOfTheChain() {
    var first = EventChainHmac.compute(KEY, EventChainHmac.GENESIS, RECORD);
    var second = EventChainHmac.compute(KEY, first, ALERT);

    var tamperedFirst =
        EventChainHmac.compute(
            KEY, EventChainHmac.GENESIS, copy(RECORD, Map.of("title", "Outra janela")));

    assertThat(EventChainHmac.compute(KEY, tamperedFirst, ALERT)).isNotEqualTo(second);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "3F7A9C1E5B2D4F6081A3C5E7F9B1D3F5A7C9E1B3D5F7A9C1E3B5D7F9A1C3E5F7",
        "3f7a9c1e5b2d4f6081a3c5e7f9b1d3f5a7c9e1b3d5f7a9c1e3b5d7f9a1c3e5f",
        "3f7a9c1e5b2d4f6081a3c5e7f9b1d3f5a7c9e1b3d5f7a9c1e3b5d7f9a1c3e5f7a",
        "zz7a9c1e5b2d4f6081a3c5e7f9b1d3f5a7c9e1b3d5f7a9c1e3b5d7f9a1c3e5f7"
      })
  void refusesAPreviousHmacOutsideTheFormat(String previous) {
    assertThatThrownBy(() -> EventChainHmac.compute(KEY, previous, ALERT))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> EventChainHmac.canonicalMessage(previous, ALERT))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void refusesAnAbsentPreviousHmac() {
    assertThatThrownBy(() -> EventChainHmac.canonicalMessage(null, ALERT))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "chave-sintetica-nao-base64!", "QUJD$"})
  void refusesAKeyThatIsNotBase64WithoutEchoingIt(String key) {
    assertThatThrownBy(() -> EventChainHmac.compute(key, PREVIOUS, ALERT))
        .isInstanceOf(IllegalArgumentException.class)
        .hasNoCause()
        .satisfies(
            error -> {
              if (!key.isEmpty()) {
                assertThat(error.getMessage()).doesNotContain(key);
              }
              assertThat(error.getMessage()).doesNotContain("$").doesNotContain("!");
            });
  }

  @Test
  void refusesAnAbsentKey() {
    assertThatThrownBy(() -> EventChainHmac.compute(null, PREVIOUS, ALERT))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static List<String> fieldsOf(EventHmacInput event) {
    return List.of(EventChainHmac.canonicalMessage(PREVIOUS, event).split("\n", -1));
  }

  private static EventHmacInput withOccurredAt(Instant occurredAt) {
    return new EventHmacInput(
        ALERT.id(),
        ALERT.connectionId(),
        ALERT.sequence(),
        occurredAt,
        ALERT.type(),
        ALERT.classification(),
        ALERT.blacklistItem(),
        ALERT.blacklistVersion(),
        ALERT.data(),
        ALERT.evidenceId(),
        ALERT.evidenceSha256());
  }

  private static EventHmacInput copy(EventHmacInput event, Map<String, ?> data) {
    return new EventHmacInput(
        event.id(),
        event.connectionId(),
        event.sequence(),
        event.occurredAt(),
        event.type(),
        event.classification(),
        event.blacklistItem(),
        event.blacklistVersion(),
        data,
        event.evidenceId(),
        event.evidenceSha256());
  }
}
