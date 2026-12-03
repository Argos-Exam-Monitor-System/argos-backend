package br.edu.argos.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.enrollment.EnrollmentDtos.ProxyInfo;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Contrato publicado pelo springdoc no profile local (SPEC-006). O profile {@code test}, ativado
 * por último, mantém o contexto sem banco e sem Flyway.
 *
 * <p>Para regenerar {@code docs/openapi/openapi.json} depois de uma mudança aprovada no contrato:
 *
 * <pre>
 * ./mvnw -pl application -am test -Dtest=OpenApiDocumentTest \
 *   -Dsurefire.failIfNoSpecifiedTests=false -Dargos.openapi.update=true
 * </pre>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class OpenApiDocumentTest {

  static final String UPDATE_PROPERTY = "argos.openapi.update";
  static final String REGENERATE_COMMAND =
      "./mvnw -pl application -am test -Dtest=OpenApiDocumentTest"
          + " -Dsurefire.failIfNoSpecifiedTests=false -D"
          + UPDATE_PROPERTY
          + "=true";

  private static final Pattern SNAKE_CASE = Pattern.compile("[a-z][a-z0-9]*(_[a-z0-9]+)*");
  private static final Set<String> SPEC_OPERATIONS =
      Set.of(
          "POST /api/v1/enrollments",
          "POST /api/v1/connections/{id}/heartbeat",
          "POST /api/v1/connections/{id}/events",
          "GET /api/v1/catalog",
          "GET /api/v1/presets",
          "POST /api/v1/presets",
          "GET /api/v1/presets/{id}",
          "PUT /api/v1/presets/{id}",
          "POST /api/v1/presets/{id}/copy",
          "DELETE /api/v1/presets/{id}",
          "GET /api/v1/sessions",
          "POST /api/v1/sessions",
          "GET /api/v1/sessions/{id}",
          "PATCH /api/v1/sessions/{id}",
          "POST /api/v1/sessions/{id}/code",
          "POST /api/v1/sessions/{id}/start",
          "POST /api/v1/sessions/{id}/end",
          "PATCH /api/v1/sessions/{id}/deadline",
          "GET /api/v1/sessions/{id}/participations",
          "POST /api/v1/participations/{id}/approve",
          "POST /api/v1/participations/{id}/reject",
          "POST /api/v1/participations/{id}/connections/{connectionId}/authorize",
          "GET /api/v1/sessions/{id}/events",
          "POST /api/v1/events/{id}/reviewed",
          "GET /api/v1/sessions/{id}/stream",
          "POST /api/v1/sessions/{id}/reports",
          "GET /api/v1/sessions/{id}/reports",
          "GET /api/v1/reports/{id}",
          "GET /api/v1/reports/{id}/download",
          "GET /api/v1/evidence/{id}/content",
          "GET /api/v1/coordination/sessions",
          "GET /api/v1/audit",
          "GET /api/v1/internal/sessions/{id}/report-data",
          "GET /api/v1/internal/sessions/{id}/participations/{participationId}/report-data",
          "GET /.well-known/jwks.json");

  @LocalServerPort private int port;

  @Autowired private ObjectMapper objectMapper;

  private JsonNode document;

  @BeforeEach
  void readDocument() throws Exception {
    var response = send("GET", "/v3/api-docs");
    assertThat(response.statusCode()).isEqualTo(200);
    document = objectMapper.readTree(response.body());
  }

  @Test
  void savedDocumentMatchesTheGeneratedContract() throws Exception {
    var saved = projectRoot().resolve("docs/openapi/openapi.json");
    if (Boolean.getBoolean(UPDATE_PROPERTY)) {
      var body = send("GET", "/v3/api-docs").body();
      Files.createDirectories(saved.getParent());
      Files.writeString(saved, body.endsWith("\n") ? body : body + "\n", StandardCharsets.UTF_8);
      return;
    }
    if (!Files.exists(saved)) {
      fail("docs/openapi/openapi.json não existe. Gere com: " + REGENERATE_COMMAND);
    }
    var expected = objectMapper.readTree(Files.readString(saved, StandardCharsets.UTF_8));
    if (!expected.equals(document)) {
      fail(
          "docs/openapi/openapi.json está desatualizado em relação ao contrato gerado. Revise a"
              + " mudança e regenere com: "
              + REGENERATE_COMMAND);
    }
  }

  @Test
  void servesTheSwaggerUiAndItsConfiguration() throws Exception {
    var ui = send("GET", "/swagger-ui/index.html");
    var config = send("GET", "/v3/api-docs/swagger-config");

    assertThat(ui.statusCode()).isEqualTo(200);
    assertThat(ui.body()).contains("swagger-ui");
    assertThat(config.statusCode()).isEqualTo(200);
    assertThat(document.path("openapi").asString()).isEqualTo("3.0.1");
    assertThat(document.path("info").path("title").asString()).isEqualTo("ARGOS API");
  }

  @Test
  void documentationAcceptsOnlyReads() throws Exception {
    assertThat(send("POST", "/v3/api-docs").statusCode()).isEqualTo(403);
    assertThat(send("DELETE", "/swagger-ui/index.html").statusCode()).isEqualTo(403);
  }

  @Test
  void publishesExactlyTheOperationsOfTheSpec() {
    assertThat(operations()).containsExactlyInAnyOrderElementsOf(SPEC_OPERATIONS);
  }

  @Test
  void keepsEveryDocumentedOperationDenied() throws Exception {
    // As rotas só serão liberadas por papel na T07; até lá nenhum exemplo pode vazar.
    for (var operation : operations()) {
      var parts = operation.split(" ", 2);
      var path = parts[1].replaceAll("\\{[^}]+}", ExampleValues.SESSION_ID);
      var response = send(parts[0], path);

      assertThat(response.statusCode()).as(operation).isEqualTo(403);
      assertThat(response.body())
          .as(operation)
          .doesNotContain(ExampleValues.PARTICIPATION_ID)
          .doesNotContain(ExampleValues.CONNECTION_ID)
          .doesNotContain(ExampleValues.REPORT_ID);
    }
  }

  @Test
  void separatesBearerApiKeyAndPublicRoutes() {
    forEachOperation(
        (key, operation) -> {
          var schemes = new TreeSet<String>();
          operation
              .path("security")
              .forEach(requirement -> schemes.addAll(requirement.propertyNames()));
          if (key.contains(" /api/v1/internal/")) {
            assertThat(schemes).as(key).containsExactly("api-key");
          } else if (key.contains(" /api/v1/")) {
            assertThat(schemes).as(key).containsExactly("bearer-jwt");
            assertThat(operation.path("x-argos-roles").isArray()).as(key).isTrue();
            assertThat(operation.path("x-argos-roles")).as(key).isNotEmpty();
            assertThat(operation.path("responses").has("401")).as(key).isTrue();
            assertThat(operation.path("responses").has("403")).as(key).isTrue();
          } else {
            assertThat(schemes).as(key).isEmpty();
          }
        });
  }

  @Test
  void documentsErrorsAsProblemDetail() {
    var codes = new TreeSet<String>();
    forEachOperation(
        (key, operation) ->
            operation
                .path("responses")
                .properties()
                .forEach(
                    entry -> {
                      var status = Integer.parseInt(entry.getKey());
                      if (status < 400) {
                        return;
                      }
                      codes.add(entry.getKey());
                      var media = entry.getValue().path("content").path("application/problem+json");
                      assertThat(media.isObject()).as(key + " " + status).isTrue();
                      assertThat(media.path("example").path("status").asInt()).isEqualTo(status);
                      var validation = status == 400 || status == 422;
                      assertThat(media.path("example").has("errors")).isEqualTo(validation);
                      if (status == 429 || status == 503) {
                        assertThat(entry.getValue().path("headers").has("Retry-After"))
                            .as(key + " " + status)
                            .isTrue();
                      }
                    }));
    assertThat(codes).containsExactly("400", "401", "403", "404", "409", "422", "429", "503");
  }

  @Test
  void usesSnakeCaseInSchemasAndQueryParameters() {
    var invalid = new ArrayList<String>();
    document
        .path("components")
        .path("schemas")
        .properties()
        .forEach(
            schema ->
                schema
                    .getValue()
                    .path("properties")
                    .propertyNames()
                    .forEach(
                        name -> {
                          if (!SNAKE_CASE.matcher(name).matches()) {
                            invalid.add(schema.getKey() + "." + name);
                          }
                        }));
    forEachOperation(
        (key, operation) ->
            operation
                .path("parameters")
                .forEach(
                    parameter -> {
                      var name = parameter.path("name").asString();
                      if ("query".equals(parameter.path("in").asString())
                          && !SNAKE_CASE.matcher(name).matches()) {
                        invalid.add(key + " ?" + name);
                      }
                    }));
    assertThat(invalid).isEmpty();
  }

  @Test
  void resolvesEveryInternalReference() {
    var schemas = document.path("components").path("schemas");
    var references = new TreeSet<String>();
    collectReferences(document, references);

    assertThat(references).isNotEmpty();
    assertThat(references)
        .allSatisfy(
            reference -> {
              assertThat(reference).startsWith("#/components/schemas/");
              assertThat(schemas.has(reference.substring("#/components/schemas/".length())))
                  .as(reference)
                  .isTrue();
            });
  }

  private static void collectReferences(JsonNode node, Set<String> references) {
    if (node.isObject()) {
      node.properties()
          .forEach(
              entry -> {
                if ("$ref".equals(entry.getKey())) {
                  references.add(entry.getValue().asString());
                } else {
                  collectReferences(entry.getValue(), references);
                }
              });
    } else if (node.isArray()) {
      node.forEach(child -> collectReferences(child, references));
    }
  }

  @Test
  void publishesTheProofTokenClaimsUsedByTheEvidenceService() {
    var claims = document.path("components").path("schemas").path("ProofTokenClaims");

    assertThat(claims.path("properties").propertyNames())
        .containsExactlyInAnyOrder(
            "iss", "aud", "jti", "iat", "exp", "session_id", "participation_id", "connection_id");
    assertThat(claims.path("required")).hasSize(8);
  }

  @Test
  void omitsAbsentFieldsFromResponses() {
    var json = objectMapper.writeValueAsString(new ProxyInfo(false, null, null));

    assertThat(objectMapper.readTree(json).propertyNames()).containsExactly("enabled");
  }

  private List<String> operations() {
    var operations = new ArrayList<String>();
    forEachOperation((key, operation) -> operations.add(key));
    return operations;
  }

  private void forEachOperation(java.util.function.BiConsumer<String, JsonNode> consumer) {
    document
        .path("paths")
        .properties()
        .forEach(
            path ->
                path.getValue()
                    .properties()
                    .forEach(
                        method ->
                            consumer.accept(
                                method.getKey().toUpperCase() + " " + path.getKey(),
                                method.getValue())));
  }

  private HttpResponse<String> send(String method, String path) throws Exception {
    var body =
        "GET".equals(method) || "DELETE".equals(method)
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString("{}");
    try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
      var request =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
              .timeout(Duration.ofSeconds(10))
              .header("Content-Type", "application/json")
              .method(method, body)
              .build();
      return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
  }

  private static Path projectRoot() {
    var directory = Path.of("").toAbsolutePath();
    while (directory != null && !Files.exists(directory.resolve("mvnw"))) {
      directory = directory.getParent();
    }
    if (directory == null) {
      throw new IllegalStateException("Raiz do projeto (mvnw) não encontrada.");
    }
    return directory;
  }
}
