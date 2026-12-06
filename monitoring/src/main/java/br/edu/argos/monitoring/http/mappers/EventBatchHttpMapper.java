package br.edu.argos.monitoring.http.mappers;

import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.ClientEventTypes;
import br.edu.argos.monitoring.domain.EventClassification;
import br.edu.argos.monitoring.http.dto.EventBatchDtos;
import br.edu.argos.monitoring.http.dto.EventBatchDtos.EventBatchAccepted;
import br.edu.argos.monitoring.http.dto.EventBatchDtos.EventBatchRequest;
import br.edu.argos.monitoring.http.dto.SharedSchemas;
import br.edu.argos.monitoring.usecases.BatchReceipt;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Conversão e regras do lote que dependem de mais de um campo (SPEC-015, seção 7.2). */
public final class EventBatchHttpMapper {

  static final String WRONG_CONNECTION = "deve ser igual ao id da conexão da rota";
  static final String UNKNOWN_TYPE = "não está no catálogo de eventos do cliente";
  static final String REPEATED_ID = "repetido no lote";
  static final String REPEATED_SEQUENCE = "repetida no lote";
  static final String SHA256_REQUIRED = "é obrigatório quando evidence_id é informado";
  static final String EVIDENCE_ID_REQUIRED = "é obrigatório quando evidence_sha256 é informado";

  private EventBatchHttpMapper() {}

  /**
   * Violações das regras entre campos e entre eventos, por campo em snake_case ({@code
   * events[3].type}), na ordem dos eventos. Vazio quando o lote é válido.
   */
  public static List<Map<String, String>> violations(UUID connectionId, EventBatchRequest request) {
    var errors = new ArrayList<Map<String, String>>();
    var ids = new HashSet<UUID>();
    var sequences = new HashSet<Long>();
    var events = request.events();
    for (var index = 0; index < events.size(); index++) {
      var event = events.get(index);
      var prefix = "events[" + index + "].";
      if (!connectionId.equals(event.connectionId())) {
        errors.add(error(prefix + "connection_id", WRONG_CONNECTION));
      }
      if (!ClientEventTypes.isClientType(event.type())) {
        errors.add(error(prefix + "type", UNKNOWN_TYPE));
      }
      if (!ids.add(event.id())) {
        errors.add(error(prefix + "id", REPEATED_ID));
      }
      if (!sequences.add(event.sequence())) {
        errors.add(error(prefix + "sequence", REPEATED_SEQUENCE));
      }
      // evidence_id e evidence_sha256 só existem juntos, no evento de print.
      if (event.evidenceId() != null && event.evidenceSha256() == null) {
        errors.add(error(prefix + "evidence_sha256", SHA256_REQUIRED));
      }
      if (event.evidenceId() == null && event.evidenceSha256() != null) {
        errors.add(error(prefix + "evidence_id", EVIDENCE_ID_REQUIRED));
      }
    }
    return errors;
  }

  public static List<ClientEvent> toEvents(EventBatchRequest request) {
    return request.events().stream().map(EventBatchHttpMapper::toEvent).toList();
  }

  public static EventBatchAccepted toResponse(BatchReceipt receipt) {
    return new EventBatchAccepted(receipt.accepted(), receipt.receivedAt());
  }

  private static ClientEvent toEvent(EventBatchDtos.ClientEvent event) {
    return new ClientEvent(
        event.id(),
        event.connectionId(),
        event.sequence(),
        event.occurredAt(),
        event.type(),
        event.classification() == SharedSchemas.EventClassification.alert
            ? EventClassification.ALERT
            : EventClassification.RECORD,
        event.blacklistItem(),
        event.blacklistVersion(),
        event.data(),
        event.hmac(),
        event.evidenceId(),
        event.evidenceSha256());
  }

  private static Map<String, String> error(String field, String message) {
    var error = new LinkedHashMap<String, String>();
    error.put("field", field);
    error.put("message", message);
    return error;
  }
}
