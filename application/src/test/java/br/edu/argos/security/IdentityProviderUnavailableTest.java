package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestUsers;
import br.edu.argos.support.WithoutDatabase;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Keycloak fora do ar (SPEC-007, CA-01 e CA-13): a aplicação sobe, o health responde, um token
 * recebe 503 e, quando o emissor volta, o token seguinte é validado.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@WithoutDatabase
class IdentityProviderUnavailableTest {

  private static final FakeIssuer ISSUER = FakeIssuer.stopped();

  @LocalServerPort private int port;

  @DynamicPropertySource
  static void issuer(DynamicPropertyRegistry registry) {
    registry.add(ApiHttpTest.ISSUER_PROPERTY, ISSUER::issuer);
  }

  @AfterAll
  static void stopIssuer() {
    ISSUER.close();
  }

  @Test
  void startsWithoutTheIssuerAndRecoversWhenItComesBack() throws Exception {
    assertThat(get("/actuator/health", null).statusCode()).isEqualTo(200);

    var token =
        ISSUER.accessToken(TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, "professor");
    var unavailable = get("/api/v1/catalog", token);

    assertThat(unavailable.statusCode()).isEqualTo(503);
    assertThat(unavailable.headers().firstValue("Content-Type"))
        .hasValue("application/problem+json");
    assertThat(unavailable.headers().firstValue("WWW-Authenticate")).isEmpty();
    var problem = ApiHttpTest.json(unavailable.body());
    assertThat(problem.path("type").asString()).isEqualTo("urn:argos:problem:service-unavailable");
    assertThat(problem.path("title").asString()).isEqualTo("Serviço indisponível");
    assertThat(problem.path("detail").asString())
        .isEqualTo("Não foi possível validar a credencial agora. Tente novamente.");
    assertThat(problem.path("instance").asString()).isEqualTo("/api/v1/catalog");
    assertThat(unavailable.body()).doesNotContain("Exception").doesNotContain("127.0.0.1");

    ISSUER.start();

    assertThat(get("/api/v1/catalog", token).statusCode()).isEqualTo(200);
  }

  private HttpResponse<String> get(String path, String token) throws Exception {
    try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
      var builder =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
              .timeout(Duration.ofSeconds(15))
              .GET();
      if (token != null) {
        builder.header("Authorization", "Bearer " + token);
      }
      return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
  }
}
