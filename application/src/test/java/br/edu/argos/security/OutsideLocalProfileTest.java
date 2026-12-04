package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestUsers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fora dos profiles {@code local} e {@code test}, os controllers de exemplo da T05 não existem: uma
 * rota ainda não implementada responde 404, e não dados fictícios (SPEC-007, revisão 1.1.0). O
 * contexto sobe sem profile, como em um ambiente compartilhado, com o emissor informado.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "server.address=127.0.0.1",
      "spring.flyway.enabled=false",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
          + "org.springframework.modulith.events.jpa.JpaEventPublicationAutoConfiguration,"
          + "org.springframework.modulith.events.config.EventPublicationAutoConfiguration"
    })
class OutsideLocalProfileTest {

  @Autowired private ApplicationContext context;

  @LocalServerPort private int port;

  @DynamicPropertySource
  static void issuer(DynamicPropertyRegistry registry) {
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
  }

  @Test
  void runsWithoutAnyExampleController() {
    assertThat(context.getEnvironment().getActiveProfiles()).isEmpty();
    assertThat(context.getBeansWithAnnotation(RestController.class).values())
        .noneMatch(bean -> bean.getClass().getName().startsWith("br.edu.argos.contract."));
  }

  @Test
  void answersNotFoundForARouteNotImplementedYet() throws Exception {
    var token =
        FakeIssuer.shared()
            .accessToken(TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, "professor");

    var response = get("/api/v1/catalog", token);

    assertThat(response.statusCode()).isEqualTo(404);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    var problem = ApiHttpTest.json(response.body());
    assertThat(problem.path("type").asString()).isEqualTo("urn:argos:problem:not-found");
    assertThat(problem.path("instance").asString()).isEqualTo("/api/v1/catalog");
  }

  @Test
  void stillRequiresTheTokenBeforeAnything() throws Exception {
    assertThat(get("/api/v1/catalog", null).statusCode()).isEqualTo(401);
  }

  private HttpResponse<String> get(String path, String token) throws Exception {
    try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
      var builder =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
              .timeout(Duration.ofSeconds(10))
              .GET();
      if (token != null) {
        builder.header("Authorization", "Bearer " + token);
      }
      return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
  }
}
