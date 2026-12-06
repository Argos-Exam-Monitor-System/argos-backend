package br.edu.argos.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class ReportReservationHttpIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  private static final String KEY = UUID.randomUUID().toString();
  private static final String DATA_KEY = UUID.randomUUID().toString();
  private static final HttpClient CLIENT = HttpClient.newHttpClient();

  @LocalServerPort private int port;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private PlatformTransactionManager transactionManager;

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    registry.add(ApiHttpTest.EVENT_CONSUMER_STARTUP_PROPERTY, () -> "false");
    registry.add("ARGOS_REPORT_RESERVATION_API_KEY", () -> KEY);
    registry.add("ARGOS_REPORT_DATA_API_KEY", () -> DATA_KEY);
  }

  @Test
  void isolatesTheKeyFromPublicRoutesAndBothT51Routes() throws Exception {
    var report = createReport();
    var path = report.path("/acquire");
    var body = attempt(UUID.randomUUID());
    var jwt =
        FakeIssuer.shared().accessToken(UUID.randomUUID().toString(), "90000009", "professor");

    var missing = send("POST", path, body, null, null);
    assertThat(missing.statusCode()).isEqualTo(401);
    assertThat(missing.headers().firstValue("WWW-Authenticate")).hasValue("ApiKey");
    assertThat(ApiHttpTest.json(missing.body()).path("type").asString())
        .isEqualTo("urn:argos:problem:unauthorized");
    assertThat(send("POST", path, body, UUID.randomUUID().toString(), null).statusCode())
        .isEqualTo(401);
    assertThat(send("POST", path, body, null, jwt).statusCode()).isEqualTo(401);
    assertThat(send("POST", path, body, KEY, jwt).statusCode()).isEqualTo(200);
    var duplicate = request("POST", path, body, KEY, null).header("X-API-Key", KEY).build();
    assertThat(CLIENT.send(duplicate, HttpResponse.BodyHandlers.ofString()).statusCode())
        .isEqualTo(401);
    assertThat(send("GET", path, null, KEY, null).statusCode()).isEqualTo(403);
    assertThat(send("GET", report.path("/another-operation"), null, KEY, null).statusCode())
        .isEqualTo(403);
    assertThat(send("GET", "/api/v1/reports/" + report.id(), null, KEY, null).statusCode())
        .isEqualTo(401);
    var session = "/api/v1/internal/sessions/" + report.session();
    assertThat(send("GET", session + "/report-data", null, KEY, jwt).statusCode()).isEqualTo(401);
    assertThat(
            send(
                    "GET",
                    session + "/participations/" + UUID.randomUUID() + "/report-data",
                    null,
                    KEY,
                    jwt)
                .statusCode())
        .isEqualTo(401);
  }

  @Test
  void competesOnTheDatabaseAndReplaysTheWinningAcquisition() throws Exception {
    var report = createReport();
    var a = attempt(UUID.randomUUID());
    var b = attempt(UUID.randomUUID());
    var requests =
        new TransactionTemplate(transactionManager)
            .execute(
                status -> {
                  jdbc.queryForObject(
                      "SELECT id FROM relatorios WHERE id = ? FOR UPDATE", UUID.class, report.id());
                  var first =
                      CLIENT.sendAsync(
                          request("POST", report.path("/acquire"), a, KEY, null).build(),
                          HttpResponse.BodyHandlers.ofString());
                  var second =
                      CLIENT.sendAsync(
                          request("POST", report.path("/acquire"), b, KEY, null).build(),
                          HttpResponse.BodyHandlers.ofString());
                  await()
                      .atMost(Duration.ofSeconds(10))
                      .untilAsserted(
                          () ->
                              assertThat(
                                      jdbc.queryForObject(
                                          """
                                  SELECT count(*) FROM pg_stat_activity
                                  WHERE datname = current_database() AND wait_event_type = 'Lock'
                                      AND query LIKE 'SELECT sessao_id, status_geracao%FOR UPDATE'
                                  """,
                                          Integer.class))
                                  .isEqualTo(2));
                  return List.of(first, second);
                });
    var one = requests.getFirst().get(10, TimeUnit.SECONDS);
    var two = requests.getLast().get(10, TimeUnit.SECONDS);
    assertThat(List.of(one.statusCode(), two.statusCode())).containsExactlyInAnyOrder(200, 409);
    var won = one.statusCode() == 200 ? one : two;
    var lost = one.statusCode() == 409 ? one : two;
    assertThat(lost.headers().firstValue("Retry-After")).hasValue("1");
    assertThat(ApiHttpTest.json(lost.body()).path("code").asString())
        .isEqualTo("reservation_occupied");
    assertThat(ApiHttpTest.json(lost.body()).path("expires_at").asString()).isNotBlank();
    assertThat(ApiHttpTest.json(lost.body()).has("lease")).isFalse();
    var grant = ApiHttpTest.json(won.body());
    assertThat(grant.path("state").asString()).isEqualTo("granted");
    assertThat(json("POST", report.path("/acquire"), won == one ? a : b, 200)).isEqualTo(grant);
  }

  @Test
  void resumesFinalizationRejectsStaleLeaseAndReplaysReadyReceipt() throws Exception {
    var report = createReport();
    assertThat(json("GET", report.path("/finalization"), null, 200).path("state").asString())
        .isEqualTo("not_started");
    var a = json("POST", report.path("/acquire"), attempt(UUID.randomUUID()), 200).path("lease");
    var renewed = json("POST", report.path("/renew"), proof(a), 200);
    assertThat(renewed.path("token")).isEqualTo(a.path("token"));
    var staged =
        """
        {"lease":%s,"temporary_key":"tmp/synthetic.pdf","temporary_version":"staged-v1","pdf":%s}
        """
            .formatted(proof(a), report.pdf());
    var finalization = json("POST", report.path("/finalization"), staged, 200);
    assertThat(json("POST", report.path("/finalization"), staged, 200)).isEqualTo(finalization);
    assertThat(json("GET", report.path("/finalization"), null, 200).path("finalization"))
        .isEqualTo(finalization);

    var release = send("POST", report.path("/release"), proof(a), KEY, null);
    assertThat(release.statusCode()).isEqualTo(204);
    var takeover = json("POST", report.path("/acquire"), attempt(UUID.randomUUID()), 200);
    var b = takeover.path("lease");
    assertThat(b.path("version").asLong()).isEqualTo(a.path("version").asLong() + 1);
    assertThat(b.path("token")).isNotEqualTo(a.path("token"));
    assertThat(takeover.path("finalization")).isEqualTo(finalization);
    assertThat(
            json("POST", report.path("/ready"), ready(a, finalization, report), 409)
                .path("code")
                .asString())
        .isEqualTo("reservation_lost");
    assertThat(json("POST", report.path("/failed"), failed(b, 2), 409).path("code").asString())
        .isEqualTo("finalization_started");

    var ready = ready(b, finalization, report);
    var authorized = json("POST", report.path("/ready"), ready, 200);
    assertThat(authorized.path("receipt").asString()).isNotBlank();
    assertThat(json("POST", report.path("/ready"), ready, 200)).isEqualTo(authorized);
    var concluded = json("POST", report.path("/acquire"), attempt(UUID.randomUUID()), 200);
    assertThat(concluded.path("state").asString()).isEqualTo("concluded");
    assertThat(concluded.path("completion")).isEqualTo(authorized);
    assertThat(concluded.has("lease")).isFalse();
    assertThat(json("GET", report.path("/finalization"), null, 200).path("completion"))
        .isEqualTo(authorized);
  }

  @Test
  void validatesFailedAndReplaysItsReceipt() throws Exception {
    var report = createReport();
    var lease =
        json("POST", report.path("/acquire"), attempt(UUID.randomUUID()), 200).path("lease");
    assertThat(json("POST", report.path("/failed"), failed(lease, 1), 409).path("code").asString())
        .isEqualTo("not_last_delivery");
    var failed = failed(lease, 2);
    var authorized = json("POST", report.path("/failed"), failed, 200);
    assertThat(authorized.path("status").asString()).isEqualTo("failed");
    assertThat(authorized.path("receipt").asString()).isNotBlank();
    assertThat(json("POST", report.path("/failed"), failed, 200)).isEqualTo(authorized);
  }

  @Test
  void rejectsMalformedBodiesAndUnknownReports() throws Exception {
    var report = createReport();
    json("POST", report.path("/acquire"), "{}", 400);
    json("POST", report.path("/renew"), "{\"version\":0}", 400);
    var lease =
        json("POST", report.path("/acquire"), attempt(UUID.randomUUID()), 200).path("lease");
    json(
        "POST",
        report.path("/finalization"),
        """
        {"lease":%s,"temporary_key":"tmp/synthetic.pdf","temporary_version":"null","pdf":%s}
        """
            .formatted(proof(lease), report.pdf()),
        400);
    var unknown = new Report(UUID.randomUUID(), report.session());
    assertThat(json("GET", unknown.path("/finalization"), null, 404).path("code").asString())
        .isEqualTo("unknown_report");
  }

  private JsonNode json(String method, String path, String body, int status) throws Exception {
    var response = send(method, path, body, KEY, null);
    assertThat(response.statusCode()).as("%s %s", method, path).isEqualTo(status);
    return ApiHttpTest.json(response.body());
  }

  private HttpResponse<String> send(String method, String path, String body, String key, String jwt)
      throws Exception {
    return CLIENT.send(
        request(method, path, body, key, jwt).build(), HttpResponse.BodyHandlers.ofString());
  }

  private HttpRequest.Builder request(
      String method, String path, String body, String key, String jwt) {
    var builder =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(25))
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body));
    if (body != null) {
      builder.header("Content-Type", "application/json");
    }
    if (key != null) {
      builder.header("X-API-Key", key);
    }
    if (jwt != null) {
      builder.header("Authorization", "Bearer " + jwt);
    }
    return builder;
  }

  private Report createReport() {
    var fixtures = new RelationalFixtures(jdbc);
    var session = fixtures.standaloneSession();
    return new Report(fixtures.report(session, null, fixtures.user(), "geral"), session);
  }

  private static String attempt(UUID id) {
    return "{\"attempt_id\":\"%s\"}".formatted(id);
  }

  private static String proof(JsonNode lease) {
    return "{\"token\":%s,\"version\":%s}".formatted(lease.path("token"), lease.path("version"));
  }

  private static String ready(JsonNode lease, JsonNode finalization, Report report) {
    return """
        {"lease":%s,"finalization_id":%s,"definitive_version":"stored-v1","pdf":%s}
        """
        .formatted(proof(lease), finalization.path("finalization_id"), report.pdf());
  }

  private static String failed(JsonNode lease, int count) {
    return """
        {"lease":%s,"delivery_count":%s,"error":"Falha de teste."}
        """
        .formatted(proof(lease), count);
  }

  private record Report(UUID id, UUID session) {
    String path(String operation) {
      return "/api/v1/internal/reports/" + id + "/generation-reservation" + operation;
    }

    String pdf() {
      return """
          {"storage_key":"relatorios/%s/%s.pdf","sha256":"%s","size":50,"pages":2}
          """
          .formatted(session, id, RelationalFixtures.HASH);
    }
  }
}
