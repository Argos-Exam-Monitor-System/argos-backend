package br.edu.argos;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.support.WithoutDatabase;
import jakarta.validation.Validator;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = "ARGOS_REPORT_DATA_API_KEY=")
@WithoutDatabase
@Import(ArgosApplicationTest.ProtectedProbe.class)
class ArgosApplicationTest {

  @LocalServerPort private int port;

  @Autowired private ConfigurableApplicationContext context;

  @Autowired private ObjectMapper objectMapper;

  @Test
  void loadsApplicationContextWithoutExternalInfrastructure() {
    assertThat(context.isActive()).isTrue();
    assertThat(context.getEnvironment().getActiveProfiles()).containsExactly("test");
    assertThat(context.getBean(ArgosApplication.class)).isNotNull();
    // A cadeia da documentação só existe com o springdoc ligado.
    assertThat(context.getBeansOfType(SecurityFilterChain.class))
        .containsOnlyKeys(
            "metricsSecurityFilterChain",
            "reportDataSecurityFilterChain",
            "reportReservationSecurityFilterChain",
            "publicKeysSecurityFilterChain",
            "closedRoutesSecurityFilterChain",
            "apiSecurityFilterChain",
            "securityFilterChain");
    assertThat(context.getBean(Validator.class)).isNotNull();
    assertThat(context.getBeansOfType(UserDetailsService.class)).isEmpty();
  }

  @Test
  void exposesOnlyHealthStatusWithoutAuthentication() throws Exception {
    var response = get("/actuator/health");

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(objectMapper.readTree(response.body()))
        .isEqualTo(
            objectMapper.readTree("{\"status\":\"UP\",\"groups\":[\"liveness\",\"readiness\"]}"));
    assertThat(response.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
  }

  @Test
  void deniesAnExistingApplicationEndpointByDefault() throws Exception {
    // O controller existe apenas no teste: 403 não pode ser confundido com um simples 404.
    var mappings =
        context.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class);
    assertThat(mappings.getHandlerMethods().values())
        .anyMatch(handler -> handler.getBeanType().equals(ProtectedProbe.class));

    var response = get("/foundation-security-probe");

    assertThat(response.statusCode()).isEqualTo(403);
    assertThat(response.body()).doesNotContain("probe-reached");
    assertThat(response.headers().firstValue("Location")).isEmpty();
    assertThat(response.headers().firstValue("WWW-Authenticate")).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/unimplemented",
        "/actuator/env",
        "/actuator/beans",
        "/actuator/configprops",
        "/login",
        // Fora do profile local o springdoc fica desligado e a documentação não é exposta.
        "/v3/api-docs",
        "/v3/api-docs/swagger-config",
        "/swagger-ui.html",
        "/swagger-ui/index.html",
        // Rotas internas fora da T51 e da T48 continuam fechadas, com ou sem token (SPEC-007,
        // seção 7.4). O resto de /.well-known continua fechado; só o JWKS é público (SPEC-014).
        "/api/v1/internal/unimplemented",
        "/.well-known/openid-configuration"
      })
  void deniesUnimplementedAndAdministrativeEndpoints(String path) throws Exception {
    assertThat(get(path).statusCode()).isEqualTo(403);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/api/v1/internal/sessions/9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a/report-data",
        "/api/v1/internal/sessions/9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a/participations/5a8f0c2e-1b3d-4e5a-8a9b-0c1d2e3f4a5b/report-data"
      })
  void disablesReportDataWhenItsKeyIsUnconfigured(String path) throws Exception {
    assertThat(get(path).statusCode()).isEqualTo(503);
  }

  @ParameterizedTest
  @ValueSource(strings = {"/api/sessions", "/api/v1/sessions", "/api/v1/catalog"})
  void requiresABearerTokenOnTheApi(String path) throws Exception {
    var response = get(path);

    // A matriz por papel é verificada no ApiAuthorizationMatrixTest (SPEC-007).
    assertThat(response.statusCode()).isEqualTo(401);
    assertThat(response.headers().firstValue("WWW-Authenticate")).contains("Bearer");
  }

  private HttpResponse<String> get(String path) throws Exception {
    try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
      var request =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
              .timeout(Duration.ofSeconds(5))
              .GET()
              .build();
      return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
  }

  @RestController
  static class ProtectedProbe {

    @GetMapping("/foundation-security-probe")
    String probe() {
      return "probe-reached";
    }
  }
}
