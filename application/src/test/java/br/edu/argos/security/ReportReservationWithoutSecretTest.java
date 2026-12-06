package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.support.ApiHttpTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "ARGOS_REPORT_RESERVATION_API_KEY=")
class ReportReservationWithoutSecretTest extends ApiHttpTest {

  @Test
  void failsClosedWhenTheSecretIsUnconfigured() throws Exception {
    var path =
        "/api/v1/internal/reports/" + UUID.randomUUID() + "/generation-reservation/finalization";
    var missing = send("GET", path, null, null);
    assertThat(missing.statusCode()).isEqualTo(503);
    assertThat(json(missing.body()).path("type").asString())
        .isEqualTo("urn:argos:problem:service-unavailable");
    assertThat(
            send("GET", path, null, null, Map.of("X-API-Key", UUID.randomUUID().toString()))
                .statusCode())
        .isEqualTo(503);
  }
}
