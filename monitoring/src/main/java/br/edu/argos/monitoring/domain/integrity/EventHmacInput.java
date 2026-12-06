package br.edu.argos.monitoring.domain.integrity;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Campos de um evento do cliente que entram no HMAC encadeado, nos tipos do {@code ClientEvent} do
 * OpenAPI (SPEC-012). Todos aceitam {@code null}: campo ausente entra como texto vazio (decisão
 * {@code T16}). O {@code hmac_anterior} não faz parte do evento e é passado à parte.
 */
public record EventHmacInput(
    UUID id,
    UUID connectionId,
    Long sequence,
    Instant occurredAt,
    String type,
    Classification classification,
    String blacklistItem,
    Integer blacklistVersion,
    Map<String, ?> data,
    UUID evidenceId,
    String evidenceSha256) {

  public EventHmacInput {
    data = data == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(data));
  }

  /** Classificação com o valor do JSON, nunca o do banco (decisão {@code 0412-classification}). */
  public enum Classification {
    RECORD("record"),
    ALERT("alert");

    private final String jsonValue;

    Classification(String jsonValue) {
      this.jsonValue = jsonValue;
    }

    public String jsonValue() {
      return jsonValue;
    }
  }
}
