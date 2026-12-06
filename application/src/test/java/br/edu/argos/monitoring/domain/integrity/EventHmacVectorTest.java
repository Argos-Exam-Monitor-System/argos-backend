package br.edu.argos.monitoring.domain.integrity;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.monitoring.domain.integrity.EventHmacInput.Classification;
import br.edu.argos.support.ApiHttpTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Vetor comum do HMAC encadeado (T16; SPEC-012, CA-01; NFR-21 base).
 *
 * <p>{@code docs/vetor-hmac.json} é cópia idêntica de {@code
 * argos-infra/docs/project/contratos/vetor-hmac.json}; o cliente e o argos-evidence rodam o mesmo
 * teste em Rust com o mesmo arquivo.
 */
class EventHmacVectorTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Campos do evento que entram no HMAC (decisões {@code T16} e {@code 0412-HMAC}). */
  private static final Set<String> EVENT_FIELDS =
      Set.of(
          "id",
          "connection_id",
          "sequence",
          "occurred_at",
          "type",
          "classification",
          "blacklist_item",
          "blacklist_version",
          "data",
          "evidence_id",
          "evidence_sha256");

  private static String key;
  private static List<JsonNode> cases;

  @BeforeAll
  static void readVector() throws IOException {
    var file = ApiHttpTest.projectRoot().resolve("docs/vetor-hmac.json");
    var vector = JSON.readTree(Files.readString(file, StandardCharsets.UTF_8));
    key = vector.required("chave_base64").asString();
    cases = new ArrayList<>();
    vector.required("casos").forEach(cases::add);
  }

  @Test
  void hasThreeChainedEventsStartingAtSequenceOne() {
    assertThat(cases).hasSize(3);
    var expectedPrevious = EventChainHmac.GENESIS;
    for (var index = 0; index < cases.size(); index++) {
      var item = cases.get(index);
      assertThat(item.required("evento").required("sequence").asLong()).isEqualTo(index + 1L);
      assertThat(item.required("hmac_anterior").asString()).isEqualTo(expectedPrevious);
      expectedPrevious = item.required("hmac").asString();
    }
  }

  @Test
  void eventsUseOnlyTheFieldsOfTheCanonicalForm() {
    for (var item : cases) {
      assertThat(item.required("evento").propertyNames()).isSubsetOf(EVENT_FIELDS);
    }
  }

  @Test
  void javaBuildsTheSameCanonicalMessages() {
    for (var item : cases) {
      assertThat(
              EventChainHmac.canonicalMessage(
                  item.required("hmac_anterior").asString(), toInput(item.required("evento"))))
          .as("mensagem do evento %s", item.required("evento").required("sequence"))
          .isEqualTo(item.required("mensagem_canonica").asString());
    }
  }

  @Test
  void javaComputesTheSameHmacsAlongTheChain() {
    var previous = EventChainHmac.GENESIS;
    for (var item : cases) {
      var hmac = EventChainHmac.compute(key, previous, toInput(item.required("evento")));

      assertThat(hmac)
          .as("HMAC do evento %s", item.required("evento").required("sequence"))
          .isEqualTo(item.required("hmac").asString());
      previous = hmac;
    }
  }

  /** Lê o evento como a API lê o {@code ClientEvent}: campo ausente fica {@code null}. */
  private static EventHmacInput toInput(JsonNode event) {
    return new EventHmacInput(
        uuid(event, "id"),
        uuid(event, "connection_id"),
        event.has("sequence") ? event.get("sequence").asLong() : null,
        event.has("occurred_at") ? Instant.parse(event.get("occurred_at").asString()) : null,
        text(event, "type"),
        event.has("classification")
            ? Classification.valueOf(
                event.get("classification").asString().toUpperCase(Locale.ROOT))
            : null,
        text(event, "blacklist_item"),
        event.has("blacklist_version") ? event.get("blacklist_version").asInt() : null,
        event.has("data")
            ? JSON.convertValue(event.get("data"), new TypeReference<Map<String, Object>>() {})
            : null,
        uuid(event, "evidence_id"),
        text(event, "evidence_sha256"));
  }

  private static UUID uuid(JsonNode event, String field) {
    return event.has(field) ? UUID.fromString(event.get(field).asString()) : null;
  }

  private static String text(JsonNode event, String field) {
    return event.has(field) ? event.get(field).asString() : null;
  }
}
