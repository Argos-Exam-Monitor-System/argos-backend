package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.WithoutDatabase;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** CT-098/099: somente a responsabilidade HTTP da API; nenhum login real ou SUAP. */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "argos.resilience.retry-wait-duration=PT0S",
      "argos.metrics.api-key=chave-sintetica-metricas"
    })
@ActiveProfiles("test")
@WithoutDatabase
class KeycloakResilienceHttpTest {

  private static final FakeIssuer ISSUER = FakeIssuer.stopped().start();

  @LocalServerPort private int port;
  @Autowired private CircuitBreakerRegistry circuits;

  @DynamicPropertySource
  static void configure(DynamicPropertyRegistry registry) {
    registry.add(ApiHttpTest.ISSUER_PROPERTY, ISSUER::issuer);
  }

  @BeforeEach
  void reset() {
    circuits.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    ISSUER.jwksStatus(200);
    ISSUER.failNextJwksRequests(0);
    ISSUER.rotateKey();
  }

  @AfterAll
  static void close() {
    ISSUER.close();
  }

  @Test
  void cachedKeyWorksOfflineAndAuthenticationErrorsDoNotOpenTheCircuit() throws Exception {
    var valid = ISSUER.accessToken("docente-sintetico", "90000001", "professor");
    assertThat(get("/api/v1/catalog", valid, null).statusCode()).isEqualTo(200);
    var calls = ISSUER.jwksRequests();
    ISSUER.jwksStatus(503);
    assertThat(get("/api/v1/catalog", valid, null).statusCode()).isEqualTo(200);
    var expired =
        ISSUER.accessToken(
            claims -> claims.expirationTime(Date.from(Instant.now().minusSeconds(120))));
    assertThat(get("/api/v1/catalog", expired, null).statusCode()).isEqualTo(401);
    // Assinatura alterada, mantendo o kid que está no cache.
    var parts = valid.split("\\.");
    var signature = parts[2];
    var invalid =
        parts[0]
            + "."
            + parts[1]
            + "."
            + (signature.charAt(0) == 'A' ? 'B' : 'A')
            + signature.substring(1);
    assertThat(get("/api/v1/catalog", invalid, null).statusCode()).isEqualTo(401);
    assertThat(get("/api/v1/catalog", "malformado", null).statusCode()).isEqualTo(401);
    assertThat(get("/api/v1/catalog", null, null).statusCode()).isEqualTo(401);
    var participant = ISSUER.accessToken("aluno-sintetico", "90000002", "participante");
    assertThat(get("/api/v1/catalog", participant, null).statusCode()).isEqualTo(403);
    assertThat(ISSUER.jwksRequests()).isEqualTo(calls);
    assertThat(circuits.circuitBreaker("keycloak").getMetrics().getNumberOfFailedCalls()).isZero();
  }

  @Test
  void limitsRetriesOpensOnlyKeycloakAndRecoversAfterRotation() throws Exception {
    var token = ISSUER.accessToken("docente-sintetico", "90000001", "professor");
    var before = ISSUER.jwksRequests();
    ISSUER.jwksStatus(503);
    for (var index = 0; index < 5; index++) {
      var response = get("/api/v1/catalog", token, null);
      assertThat(response.statusCode()).as(response.body()).isEqualTo(503);
      assertThat(response.body())
          .contains("urn:argos:problem:service-unavailable")
          .doesNotContain("Exception", "127.0.0.1");
    }
    assertThat(ISSUER.jwksRequests() - before).isEqualTo(15);
    assertThat(circuits.circuitBreaker("keycloak").getState()).isEqualTo(CircuitBreaker.State.OPEN);
    assertThat(circuits.circuitBreaker("minio").getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    assertThat(get("/api/v1/catalog", token, null).statusCode()).isEqualTo(503);
    assertThat(ISSUER.jwksRequests() - before).isEqualTo(15);
    assertThat(get("/actuator/health/liveness", null, null).statusCode()).isEqualTo(200);
    var scrape = get("/actuator/prometheus", "malformado", "chave-sintetica-metricas");
    assertThat(scrape.statusCode()).isEqualTo(200);
    assertThat(scrape.body())
        .contains(
            "argos_events_accepted_total",
            "argos_alerts_generated_total",
            "argos_batches_rejected_total",
            "resilience4j_circuitbreaker_state",
            "resilience4j_circuitbreaker_calls_seconds_count",
            "resilience4j_retry_calls_total",
            "name=\"minio\"",
            "name=\"keycloak\"");
    ISSUER.jwksStatus(200);
    // A transição explícita evita esperar os 10 s do relógio no teste.
    var circuit = circuits.circuitBreaker("keycloak");
    circuit.transitionToHalfOpenState();
    assertThat(get("/api/v1/catalog", token, null).statusCode()).isEqualTo(200);
    ISSUER.rotateKey();
    var rotated = ISSUER.accessToken("docente-sintetico", "90000001", "professor");
    assertThat(get("/api/v1/catalog", rotated, null).statusCode()).isEqualTo(200);
    assertThat(circuit.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
  }

  @Test
  void transientFailureThenSuccessIsOneSuccessfulLogicalCall() throws Exception {
    ISSUER.failNextJwksRequests(1);
    var before = ISSUER.jwksRequests();
    var token = ISSUER.accessToken("docente-sintetico", "90000001", "professor");
    assertThat(get("/api/v1/catalog", token, null).statusCode()).isEqualTo(200);
    assertThat(ISSUER.jwksRequests() - before).isEqualTo(2);
    assertThat(circuits.circuitBreaker("keycloak").getMetrics().getNumberOfFailedCalls()).isZero();
    assertThat(circuits.circuitBreaker("keycloak").getMetrics().getNumberOfSuccessfulCalls())
        .isEqualTo(1);
  }

  @Test
  void permanentHttpFailureIsNotRetriedOrRecordedAsTransient() throws Exception {
    ISSUER.jwksStatus(404);
    var before = ISSUER.jwksRequests();
    var token = ISSUER.accessToken("docente-sintetico", "90000001", "professor");
    assertThat(get("/api/v1/catalog", token, null).statusCode()).isEqualTo(503);
    assertThat(ISSUER.jwksRequests() - before).isEqualTo(1);
    assertThat(circuits.circuitBreaker("keycloak").getMetrics().getNumberOfFailedCalls()).isZero();
  }

  @Test
  void scrapeRequiresItsOwnKeyAndOtherActuatorEndpointsStayClosed() throws Exception {
    assertThat(get("/actuator/prometheus", null, null).statusCode()).isEqualTo(403);
    assertThat(get("/actuator/prometheus", null, "errada").statusCode()).isEqualTo(403);
    var token = ISSUER.accessToken("docente-sintetico", "90000001", "professor");
    assertThat(get("/actuator/prometheus", token, null).statusCode()).isEqualTo(403);
    for (var path : new String[] {"env", "configprops", "heapdump", "shutdown", "beans"}) {
      assertThat(get("/actuator/" + path, null, "chave-sintetica-metricas").statusCode())
          .isEqualTo(403);
    }
    var scrape = get("/actuator/prometheus", null, "chave-sintetica-metricas");
    assertThat(scrape.statusCode()).isEqualTo(200);
    assertThat(scrape.body())
        .doesNotContain("90000001", "docente-sintetico", "chave-sintetica-metricas");
    assertThat(circuits.circuitBreaker("keycloak").getMetrics().getNumberOfBufferedCalls())
        .isZero();
  }

  private HttpResponse<String> get(String path, String token, String apiKey) throws Exception {
    try (var client = HttpClient.newHttpClient()) {
      var builder =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
              .timeout(java.time.Duration.ofSeconds(5))
              .GET();
      if (token != null) {
        builder.header("Authorization", "Bearer " + token);
      }
      if (apiKey != null) {
        builder.header("X-API-Key", apiKey);
      }
      return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
  }
}
