package br.edu.argos.support;

import br.edu.argos.monitoring.domain.integrity.EventChainHmac;
import br.edu.argos.monitoring.domain.integrity.EventHmacInput;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;

/**
 * Faz o papel do cliente (T24), que ainda não envia eventos (SPEC-015, seção 9): monta os eventos
 * na forma do contrato e calcula a cadeia de HMAC com o {@link EventChainHmac}, como na P-01 (cada
 * chave abre uma cadeia nova). Dados sintéticos.
 */
public final class SimulatedClient {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final String connectionId;
  private final Map<Long, String> hmacs = new HashMap<>();
  private String key;
  private long keyFrom;

  SimulatedClient(String connectionId) {
    this.connectionId = connectionId;
  }

  /** Cliente sem chave, só para eventos sem HMAC ou recusados antes da conferência. */
  public static SimulatedClient withoutKey(String connectionId) {
    return new SimulatedClient(connectionId);
  }

  void useKey(String key, long fromSequence) {
    this.key = key;
    this.keyFrom = fromSequence;
  }

  public String connectionId() {
    return connectionId;
  }

  /** Evento a montar: tipo, classificação do cliente, item, versão e dados. */
  public record Draft(
      UUID id,
      Instant occurredAt,
      String type,
      String classification,
      String blacklistItem,
      Integer blacklistVersion,
      Map<String, Object> data,
      UUID evidenceId,
      String evidenceSha256) {

    public static Draft record(String type, Map<String, Object> data) {
      return new Draft(UUID.randomUUID(), now(), type, "record", null, 1, data, null, null);
    }

    public static Draft alert(String type, String item, Map<String, Object> data) {
      return new Draft(UUID.randomUUID(), now(), type, "alert", item, 1, data, null, null);
    }

    public Draft withPrint(UUID evidenceId, String sha256) {
      return new Draft(
          id,
          occurredAt,
          type,
          classification,
          blacklistItem,
          blacklistVersion,
          data,
          evidenceId,
          sha256);
    }

    public Draft withVersion(Integer version) {
      return new Draft(
          id,
          occurredAt,
          type,
          classification,
          blacklistItem,
          version,
          data,
          evidenceId,
          evidenceSha256);
    }

    public Draft at(Instant instant) {
      return new Draft(
          id,
          instant,
          type,
          classification,
          blacklistItem,
          blacklistVersion,
          data,
          evidenceId,
          evidenceSha256);
    }

    public Draft withId(UUID other) {
      return new Draft(
          other,
          occurredAt,
          type,
          classification,
          blacklistItem,
          blacklistVersion,
          data,
          evidenceId,
          evidenceSha256);
    }

    private static Instant now() {
      return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
  }

  /** Evento assinado na cadeia da chave atual. */
  public Map<String, Object> signed(long sequence, Draft draft) {
    var hmac = EventChainHmac.compute(key, previous(sequence), input(sequence, draft));
    hmacs.put(sequence, hmac);
    return json(sequence, draft, hmac);
  }

  /**
   * Evento com o HMAC calculado sobre outro {@code data}, como se o evento tivesse sido alterado na
   * fila local depois de assinado (NFR-21). A cadeia segue com esse HMAC.
   */
  public Map<String, Object> tampered(long sequence, Draft draft, Map<String, Object> signedData) {
    var original =
        new Draft(
            draft.id(),
            draft.occurredAt(),
            draft.type(),
            draft.classification(),
            draft.blacklistItem(),
            draft.blacklistVersion(),
            signedData,
            draft.evidenceId(),
            draft.evidenceSha256());
    var hmac = EventChainHmac.compute(key, previous(sequence), input(sequence, original));
    hmacs.put(sequence, hmac);
    return json(sequence, draft, hmac);
  }

  /** Evento sem HMAC, gerado sem a chave depois de reinício sem rede (PT-PD-06). */
  public Map<String, Object> unsigned(long sequence, Draft draft) {
    return json(sequence, draft, null);
  }

  /** Corpo {@code {"events":[...]}}. */
  @SafeVarargs
  public static String batch(Map<String, Object>... events) {
    return batch(List.of(events));
  }

  public static String batch(List<Map<String, Object>> events) {
    return JSON.writeValueAsString(Map.of("events", events));
  }

  private String previous(long sequence) {
    if (sequence == keyFrom) {
      return EventChainHmac.GENESIS;
    }
    var previous = hmacs.get(sequence - 1);
    if (previous == null) {
      throw new IllegalStateException("O evento anterior não foi assinado pelo teste.");
    }
    return previous;
  }

  private EventHmacInput input(long sequence, Draft draft) {
    return new EventHmacInput(
        draft.id(),
        UUID.fromString(connectionId),
        sequence,
        draft.occurredAt(),
        draft.type(),
        draft.classification().equals("alert")
            ? EventHmacInput.Classification.ALERT
            : EventHmacInput.Classification.RECORD,
        draft.blacklistItem(),
        draft.blacklistVersion(),
        draft.data(),
        draft.evidenceId(),
        draft.evidenceSha256());
  }

  private Map<String, Object> json(long sequence, Draft draft, String hmac) {
    var event = new LinkedHashMap<String, Object>();
    event.put("id", draft.id().toString());
    event.put("connection_id", connectionId);
    event.put("sequence", sequence);
    event.put("occurred_at", draft.occurredAt().toString());
    event.put("type", draft.type());
    event.put("classification", draft.classification());
    if (draft.blacklistItem() != null) {
      event.put("blacklist_item", draft.blacklistItem());
    }
    if (draft.blacklistVersion() != null) {
      event.put("blacklist_version", draft.blacklistVersion());
    }
    event.put("data", draft.data());
    if (hmac != null) {
      event.put("hmac", hmac);
    }
    if (draft.evidenceId() != null) {
      event.put("evidence_id", draft.evidenceId().toString());
      event.put("evidence_sha256", draft.evidenceSha256());
    }
    return event;
  }
}
