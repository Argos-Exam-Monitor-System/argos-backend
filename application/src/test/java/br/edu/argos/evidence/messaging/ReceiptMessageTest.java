package br.edu.argos.evidence.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.evidence.domain.InvalidEvidenceReceipt;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReceiptMessageTest {

  private static final String ID = "6c5b4a39-2817-4f06-9e5d-4c3b2a190807";
  private static final String SESSION = "9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a";
  private static final String PARTICIPATION = "5a8f0c2e-1b3d-4e5f-8a9b-0c1d2e3f4a5b";
  private static final String CONNECTION = "11bf3765-13b1-4bfb-a3f9-55151db86b43";
  private static final String PAYLOAD =
      """
      {"evidence_id":"%s","storage_key":"sessoes/%s/%s/%s.jpg","sha256":"%s",
       "size_bytes":2000000,"received_at":"2026-12-08T15:00:44.001Z"}
      """
          .formatted(ID, SESSION, PARTICIPATION, ID, "7".repeat(64));

  @Test
  void acceptsTheFiveFieldsProducedByT22AndTheAdditiveOrigin() {
    var old = read(PAYLOAD, ID);
    assertThat(old.sessionId()).isEqualTo(UUID.fromString(SESSION));
    assertThat(old.participationId()).isEqualTo(UUID.fromString(PARTICIPATION));
    assertThat(old.receipt().connectionId()).isNull();
    assertThat(old.receipt().receivedAt()).isEqualTo(Instant.parse("2026-12-08T15:00:44.001Z"));
    var future = read(PAYLOAD.replaceFirst("}", ",\"connection_id\":\"" + CONNECTION + "\"}"), ID);
    assertThat(future.receipt().connectionId()).isEqualTo(UUID.fromString(CONNECTION));
    assertThat(future.receipt().sameUpload(old.receipt())).isTrue();
  }

  @Test
  void rejectsMalformedMetadataBeforeOpeningATransaction() {
    for (var broken :
        new String[] {
          "{",
          "",
          "null",
          "[]",
          PAYLOAD + "{}",
          PAYLOAD.replaceFirst("}", ",\"connection_id\":null}"),
          PAYLOAD.replaceFirst("}", ",\"connection_id\":\"invalid\"}"),
          PAYLOAD.replace("2000000", "2000001"),
          PAYLOAD.replace("2000000", "0"),
          PAYLOAD.replace("2000000", "0.5"),
          PAYLOAD.replace("2000000", "\"2000000\""),
          PAYLOAD.replace("sessoes/", "outro/"),
          PAYLOAD.replace(".jpg", ".png"),
          PAYLOAD.replace("2026-12-08T15:00:44.001Z", "08/12/2026"),
          PAYLOAD.replace("7".repeat(64), "a")
        }) {
      assertThatThrownBy(() -> read(broken, ID)).isInstanceOf(InvalidEvidenceReceipt.class);
    }
    assertThatThrownBy(() -> read(PAYLOAD, CONNECTION)).isInstanceOf(InvalidEvidenceReceipt.class);
  }

  private static ReceiptMessage read(String json, String messageId) {
    return ReceiptMessage.read(json.getBytes(StandardCharsets.UTF_8), messageId);
  }
}
