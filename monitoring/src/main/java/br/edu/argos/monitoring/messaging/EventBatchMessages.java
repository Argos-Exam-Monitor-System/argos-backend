package br.edu.argos.monitoring.messaging;

import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.EventBatch;
import br.edu.argos.monitoring.domain.EventClassification;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;

/**
 * Mensagem de {@code api.eventos.processar} (SPEC-015, seção 7.4; {@code
 * docs/contracts/messaging.md}): {@code {connection_id, received_at, events}}, com os eventos nos
 * campos do {@code ClientEvent} e o {@code data} sem conversão, para a cadeia de HMAC.
 */
final class EventBatchMessages {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private EventBatchMessages() {}

  static byte[] write(EventBatch batch) {
    return JSON.writeValueAsBytes(
        new BatchMessage(
            batch.connectionId(),
            batch.receivedAt().toString(),
            batch.events().stream().map(EventBatchMessages::message).toList()));
  }

  /**
   * Lê a mensagem.
   *
   * @throws UnreadableMessageException se o JSON for inválido ou faltar campo obrigatório
   */
  static EventBatch read(byte[] body) {
    try {
      var message = JSON.readValue(body, BatchMessage.class);
      return new EventBatch(
          message.connectionId(),
          Instant.parse(message.receivedAt()),
          message.events().stream().map(EventBatchMessages::event).toList());
    } catch (RuntimeException unreadable) {
      // Sem a causa: a mensagem do parser pode citar trechos do conteúdo.
      throw new UnreadableMessageException();
    }
  }

  private static EventMessage message(ClientEvent event) {
    return new EventMessage(
        event.id(),
        event.connectionId(),
        event.sequence(),
        event.occurredAt().toString(),
        event.type(),
        event.classification() == EventClassification.ALERT ? "alert" : "record",
        event.blacklistItem(),
        event.blacklistVersion(),
        event.data(),
        event.hmac(),
        event.evidenceId(),
        event.evidenceSha256());
  }

  private static ClientEvent event(EventMessage message) {
    return new ClientEvent(
        message.id(),
        message.connectionId(),
        message.sequence(),
        Instant.parse(message.occurredAt()),
        message.type(),
        switch (message.classification()) {
          case "alert" -> EventClassification.ALERT;
          case "record" -> EventClassification.RECORD;
          default -> throw new IllegalArgumentException("Classificação inválida.");
        },
        message.blacklistItem(),
        message.blacklistVersion(),
        message.data(),
        message.hmac(),
        message.evidenceId(),
        message.evidenceSha256());
  }

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record BatchMessage(
      @JsonProperty("connection_id") UUID connectionId,
      @JsonProperty("received_at") String receivedAt,
      List<EventMessage> events) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record EventMessage(
      UUID id,
      @JsonProperty("connection_id") UUID connectionId,
      long sequence,
      @JsonProperty("occurred_at") String occurredAt,
      String type,
      String classification,
      @JsonProperty("blacklist_item") String blacklistItem,
      @JsonProperty("blacklist_version") Integer blacklistVersion,
      Map<String, Object> data,
      String hmac,
      @JsonProperty("evidence_id") UUID evidenceId,
      @JsonProperty("evidence_sha256") String evidenceSha256) {}

  /** A mensagem não tem como ser processada: vai direto para a DLQ (SPEC-015, Q-04). */
  static final class UnreadableMessageException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    UnreadableMessageException() {
      super("Mensagem ilegível.");
    }
  }
}
