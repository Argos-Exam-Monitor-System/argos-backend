package br.edu.argos.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base dos testes HTTP da segurança (SPEC-007, seção 9): servidor real em porta aleatória, profile
 * {@code test} e o emissor falso compartilhado. As subclasses com a mesma configuração reaproveitam
 * o contexto.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@WithoutDatabase
public abstract class ApiHttpTest {

  public static final String ISSUER_PROPERTY =
      "spring.security.oauth2.resourceserver.jwt.issuer-uri";

  /**
   * Chave de assinatura e segredo HMAC efêmeros nos testes que sobem sem o profile {@code test}
   * (SPEC-014, Q-11). Nenhuma chave fica em arquivo versionado.
   */
  public static final String EPHEMERAL_SECRETS_PROPERTY = "argos.security.allow-ephemeral-secrets";

  /**
   * Desliga o consumidor de {@code api.eventos.processar} nos testes que sobem sem o profile {@code
   * test} e não tratam do lote de eventos (SPEC-015): sem ele, o contexto tentaria consumir do
   * broker local da máquina, se houver um.
   */
  public static final String EVENT_CONSUMER_STARTUP_PROPERTY =
      "spring.rabbitmq.listener.simple.auto-startup";

  private static final HttpClient CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static JsonNode savedDocument;

  @LocalServerPort protected int port;

  @DynamicPropertySource
  static void issuer(DynamicPropertyRegistry registry) {
    registry.add(ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
  }

  /** {@code docs/openapi/openapi.json}, igual ao documento gerado ({@code OpenApiDocumentTest}). */
  public static synchronized JsonNode savedDocument() {
    if (savedDocument == null) {
      try {
        savedDocument =
            JSON.readTree(
                Files.readString(
                    projectRoot().resolve("docs/openapi/openapi.json"), StandardCharsets.UTF_8));
      } catch (IOException exception) {
        throw new UncheckedIOException(exception);
      }
    }
    return savedDocument;
  }

  public static JsonNode json(String body) {
    return JSON.readTree(body);
  }

  protected HttpResponse<String> send(
      String method, String path, String token, String body, Map<String, String> headers)
      throws Exception {
    var builder =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .timeout(Duration.ofSeconds(10))
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body));
    if (body != null) {
      builder.header("Content-Type", "application/json");
    }
    if (token != null) {
      builder.header("Authorization", "Bearer " + token);
    }
    headers.forEach(builder::header);
    return CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  protected HttpResponse<String> send(String method, String path, String token, String body)
      throws Exception {
    return send(method, path, token, body, Map.of());
  }

  public static Path projectRoot() {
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
