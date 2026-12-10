package br.edu.argos.evidence.messaging;

import br.edu.argos.evidence.domain.EvidenceReceipt;
import br.edu.argos.evidence.domain.InvalidEvidenceReceipt;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

record ReceiptMessage(EvidenceReceipt receipt, UUID sessionId, UUID participationId) {

  private static final JsonMapper JSON =
      JsonMapper.builder()
          .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
          .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
          .build();
  private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");
  private static final Pattern UUID_PATH_COMPONENT = Pattern.compile("[0-9a-f-]{36}");

  static ReceiptMessage read(byte[] body, String messageId) {
    if (body.length > 4_096) {
      throw new InvalidEvidenceReceipt("Aviso acima do limite.");
    }
    try {
      var json = JSON.readTree(body);
      if (json == null || !json.isObject()) {
        throw new InvalidEvidenceReceipt("O aviso deve ser um objeto JSON.");
      }
      var id = uuid(requiredText(json, "evidence_id"));
      var key = requiredText(json, "storage_key");
      var hash = requiredText(json, "sha256");
      var time = OffsetDateTime.parse(requiredText(json, "received_at"));
      var size = json.path("size_bytes");
      var parts = key.split("/");
      if (parts.length != 4
          || !SHA256.matcher(hash).matches()
          || !size.isIntegralNumber()
          || !size.canConvertToInt()
          || size.intValue() < 1
          || size.intValue() > EvidenceReceipt.MAX_BYTES
          || (messageId != null && !messageId.equals(id.toString()))) {
        throw new InvalidEvidenceReceipt("Metadados inválidos no aviso.");
      }
      var session = uuid(parts[1]);
      var participation = uuid(parts[2]);
      if (!EvidenceReceipt.key(session, participation, id).equals(key)) {
        throw new InvalidEvidenceReceipt("Chave do aviso diferente do formato da T22.");
      }
      var connection = json.has("connection_id") ? uuid(requiredText(json, "connection_id")) : null;
      var receipt =
          new EvidenceReceipt(
              id,
              key,
              hash,
              size.intValue(),
              time.toInstant().truncatedTo(ChronoUnit.MICROS),
              connection);
      return new ReceiptMessage(receipt, session, participation);
    } catch (JacksonException | IllegalArgumentException | DateTimeParseException failure) {
      throw new InvalidEvidenceReceipt("Formato inválido no aviso.");
    }
  }

  private static String requiredText(JsonNode json, String field) {
    var value = json.path(field);
    if (!value.isString()) {
      throw new InvalidEvidenceReceipt("Campo obrigatório inválido no aviso.");
    }
    return value.stringValue();
  }

  private static UUID uuid(String text) {
    if (!UUID_PATH_COMPONENT.matcher(text).matches()) {
      throw new InvalidEvidenceReceipt("UUID inválido no aviso.");
    }
    var id = UUID.fromString(text);
    if (!id.toString().equals(text)) {
      throw new InvalidEvidenceReceipt("UUID inválido no aviso.");
    }
    return id;
  }
}
