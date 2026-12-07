package br.edu.argos.support;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.lifecycle.Startable;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * MinIO dos testes dos relatórios (SPEC-022, Q-14): a mesma versão do argos-infra, construída a
 * partir de uma cópia byte a byte do {@code minio/Dockerfile}, porque o projeto não usa imagem
 * pública do MinIO. O build usa o CLI do Docker, como os testes da T48. As credenciais do
 * administrador são geradas a cada execução; nenhuma fica em arquivo.
 *
 * <p>Limitação: a API lê com o administrador, e não com o usuário da política {@code
 * argos-api-read}, que precisaria do {@code mc} para ser criado.
 */
public final class TestStorage implements Startable {

  /** Cópia de {@code argos-infra/minio/Dockerfile} (commit efbc9af). */
  public static final String DOCKERFILE = "minio/Dockerfile";

  public static final String DOCKERFILE_SHA256 =
      "bbe2c8f3b446c726d019911b6bb036f52ca50e785fb69e569bf39a8130674b00";

  /** {@code MINIO_VERSION} do Compose do argos-infra. */
  public static final String RELEASE = "RELEASE.2025-09-06T17-38-46Z";

  public static final String BUCKET = "argos-relatorios";

  private static final String IMAGE = "argos-backend-test-minio:2025-09-06";
  private static final int PORT = 9000;

  private final String user = "admin-" + UUID.randomUUID().toString().substring(0, 8);
  private final String password = UUID.randomUUID().toString();
  private GenericContainer<?> container;
  private S3Client client;

  @Override
  public void start() {
    container =
        new GenericContainer<>(build())
            .withCommand("server", "/data")
            .withEnv("MINIO_ROOT_USER", user)
            .withEnv("MINIO_ROOT_PASSWORD", password)
            .withExposedPorts(PORT)
            .waitingFor(
                Wait.forHttp("/minio/health/live")
                    .forPort(PORT)
                    .withStartupTimeout(Duration.ofMinutes(2)));
    container.start();
    client =
        S3Client.builder()
            .endpointOverride(URI.create(endpoint()))
            .region(Region.US_EAST_1)
            .forcePathStyle(true)
            .credentialsProvider(
                StaticCredentialsProvider.create(AwsBasicCredentials.create(user, password)))
            .httpClientBuilder(UrlConnectionHttpClient.builder())
            .build();
    client.createBucket(request -> request.bucket(BUCKET));
  }

  public String endpoint() {
    return "http://" + container.getHost() + ":" + container.getMappedPort(PORT);
  }

  public void register(DynamicPropertyRegistry registry) {
    registry.add("argos.reports.storage.endpoint", this::endpoint);
    registry.add("argos.reports.storage.access-key", () -> user);
    registry.add("argos.reports.storage.secret-key", () -> password);
    registry.add("argos.reports.storage.bucket", () -> BUCKET);
  }

  public void put(String key, byte[] bytes) {
    client.putObject(
        request -> request.bucket(BUCKET).key(key).contentType("application/pdf"),
        RequestBody.fromBytes(bytes));
  }

  public void pause() {
    container.getDockerClient().pauseContainerCmd(container.getContainerId()).exec();
  }

  public void unpause() {
    container.getDockerClient().unpauseContainerCmd(container.getContainerId()).exec();
  }

  @Override
  public void stop() {
    if (client != null) {
      client.close();
    }
    if (container != null) {
      container.stop();
    }
  }

  /** {@code docker build --target server}; o cache do Docker reaproveita as camadas já feitas. */
  private static String build() {
    var log = Path.of("target/minio/build-server.log").toAbsolutePath();
    try {
      var context = Files.createTempDirectory("argos-minio");
      try (var dockerfile = TestStorage.class.getClassLoader().getResourceAsStream(DOCKERFILE)) {
        Files.copy(dockerfile, context.resolve("Dockerfile"));
      }
      Files.createDirectories(log.getParent());
      var command =
          new ProcessBuilder(
              "docker",
              "build",
              "--network",
              "host",
              "--target",
              "server",
              "--build-arg",
              "MINIO_VERSION=" + RELEASE,
              "--tag",
              IMAGE,
              context.toString());
      var process = command.redirectErrorStream(true).redirectOutput(log.toFile()).start();
      if (!process.waitFor(15, TimeUnit.MINUTES)) {
        process.destroyForcibly();
        throw new IllegalStateException("Build do MinIO sem fim; veja " + log);
      }
      if (process.exitValue() != 0) {
        throw new IllegalStateException("Falha no build do MinIO; veja " + log);
      }
      return IMAGE;
    } catch (IOException failure) {
      throw new IllegalStateException("O build do MinIO precisa do CLI do Docker.", failure);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Build do MinIO interrompido.", interrupted);
    }
  }
}
