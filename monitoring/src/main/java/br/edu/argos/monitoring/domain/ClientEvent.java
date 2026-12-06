package br.edu.argos.monitoring.domain;

import br.edu.argos.monitoring.domain.integrity.EventHmacInput;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Evento observado pelo cliente (RN-08), com os campos do {@code ClientEvent} do OpenAPI (SPEC-006,
 * seção 7.8; SPEC-015, seção 7.2). É fato observado, não conclusão de fraude.
 *
 * @param classification classificação feita pelo cliente
 * @param blacklistVersion versão da blacklist usada pelo cliente; vazia ou 0 quando não informada
 * @param data objeto {@code data} como o cliente enviou
 * @param hmac HMAC encadeado; vazio só depois de reinício sem rede (PT-PD-06; P-02)
 * @param evidenceId print do alerta (RF-36), junto com {@code evidenceSha256}
 */
public record ClientEvent(
    UUID id,
    UUID connectionId,
    long sequence,
    Instant occurredAt,
    String type,
    EventClassification classification,
    String blacklistItem,
    Integer blacklistVersion,
    Map<String, Object> data,
    String hmac,
    UUID evidenceId,
    String evidenceSha256) {

  public ClientEvent {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(classification, "classification");
    Objects.requireNonNull(data, "data");
    data = Collections.unmodifiableMap(new LinkedHashMap<>(data));
    if (sequence < 1) {
      throw new IllegalArgumentException("A sequência começa em 1.");
    }
  }

  public boolean signed() {
    return hmac != null;
  }

  public boolean hasPrint() {
    return evidenceId != null;
  }

  /** Campos que entram no HMAC, com a classificação do cliente (0412-classification; P-06). */
  public EventHmacInput hmacInput() {
    return new EventHmacInput(
        id,
        connectionId,
        sequence,
        occurredAt,
        type,
        classification == EventClassification.ALERT
            ? EventHmacInput.Classification.ALERT
            : EventHmacInput.Classification.RECORD,
        blacklistItem,
        blacklistVersion,
        data,
        evidenceId,
        evidenceSha256);
  }
}
