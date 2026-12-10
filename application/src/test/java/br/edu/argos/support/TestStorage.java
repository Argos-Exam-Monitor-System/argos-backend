package br.edu.argos.support;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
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
import software.amazon.awssdk.services.s3.model.CompletedPart;

/**
 * MinIO dos testes dos relatórios (SPEC-022, Q-14): a mesma versão do argos-infra, construída a
 * partir de uma cópia byte a byte do {@code minio/Dockerfile}, porque o projeto não usa imagem
 * pública do MinIO. O build usa o CLI do Docker, como os testes da T48. As credenciais do
 * administrador são geradas a cada execução; nenhuma fica em arquivo.
 *
 * <p>A T23 provisiona uma credencial de leitura própria, com escopo restrito ao bucket de teste. Os
 * testes existentes de relatórios mantêm a configuração original.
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

  private static final String MC_IMAGE = "argos-backend-test-mc:2024-10-29";
  private static final String MC_RELEASE = "RELEASE.2024-10-29T15-34-59Z";

  private final String bucket;
  private final String reader = "evidence-reader";
  private final String readerPassword = UUID.randomUUID().toString();
  private final String user = "admin-" + UUID.randomUUID().toString().substring(0, 8);
  private final String password = UUID.randomUUID().toString();
  private GenericContainer<?> container;
  private S3Client client;

  public TestStorage() {
    this(BUCKET);
  }

  public TestStorage(String bucket) {
    this.bucket = bucket;
  }

  @Override
  public void start() {
    container =
        new GenericContainer<>(build("server", IMAGE, "MINIO_VERSION=" + RELEASE))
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
    client.createBucket(
        request ->
            request.bucket(bucket).objectLockEnabledForBucket(bucket.equals("argos-evidence")));
    if (bucket.equals("argos-evidence")) {
      provisionEvidenceReader();
    }
  }

  public String endpoint() {
    return "http://" + container.getHost() + ":" + container.getMappedPort(PORT);
  }

  public void register(DynamicPropertyRegistry registry) {
    registry.add("argos.reports.storage.endpoint", this::endpoint);
    registry.add("argos.reports.storage.access-key", () -> user);
    registry.add("argos.reports.storage.secret-key", () -> password);
    registry.add("argos.reports.storage.bucket", () -> bucket);
  }

  public void registerEvidence(DynamicPropertyRegistry registry) {
    registry.add("argos.evidence.storage.endpoint", this::endpoint);
    registry.add("argos.evidence.storage.access-key", () -> reader);
    registry.add("argos.evidence.storage.secret-key", () -> readerPassword);
    registry.add("argos.evidence.storage.bucket", () -> bucket);
  }

  private void provisionEvidenceReader() {
    build("client", MC_IMAGE, "MC_VERSION=" + MC_RELEASE);
    try {
      var policy = Files.createTempFile("argos-evidence-read", ".json");
      try {
        Files.writeString(
            policy,
            """
            {"Version":"2012-10-17","Statement":[
              {"Effect":"Allow","Action":["s3:GetObject","s3:GetObjectVersion"],"Resource":["arn:aws:s3:::argos-evidence/*","arn:aws:s3:::argos-relatorios/*"]},
              {"Effect":"Allow","Action":["s3:GetBucketLocation","s3:ListBucket"],"Resource":["arn:aws:s3:::argos-evidence","arn:aws:s3:::argos-relatorios"]}
            ]}
            """);
        mc(policy, "admin", "policy", "create", "fixture", "evidence-read", "/policy.json");
        mc(policy, "admin", "user", "add", "fixture", reader, readerPassword);
        mc(policy, "admin", "policy", "attach", "fixture", "evidence-read", "--user", reader);
      } finally {
        Files.deleteIfExists(policy);
      }
    } catch (IOException failure) {
      throw new IllegalStateException("Não foi possível provisionar leitor S3 de teste.", failure);
    }
  }

  private void mc(Path policy, String... args) throws IOException {
    var command =
        new java.util.ArrayList<>(
            java.util.List.of(
                "docker", "run", "--rm", "--network", "host", "-e", "MC_HOST_fixture"));
    if (policy != null) {
      command.addAll(java.util.List.of("-v", policy + ":/policy.json:ro"));
    }
    command.add(MC_IMAGE);
    command.addAll(java.util.List.of(args));
    var cli =
        new ProcessBuilder(command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD);
    cli.environment()
        .put("MC_HOST_fixture", "http://" + user + ":" + password + "@" + endpoint().substring(7));
    try {
      var process = cli.start();
      if (!process.waitFor(30, TimeUnit.SECONDS) || process.exitValue() != 0) {
        process.destroyForcibly();
        throw new IllegalStateException("Falha ao provisionar leitor S3 de teste.");
      }
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(interrupted);
    }
  }

  public void put(String key, byte[] bytes) {
    client.putObject(
        request ->
            request
                .bucket(bucket)
                .key(key)
                .contentType(bucket.equals(BUCKET) ? "application/pdf" : "image/jpeg"),
        RequestBody.fromBytes(bytes));
  }

  public void hideCurrentVersion(String key) {
    client.deleteObject(request -> request.bucket(bucket).key(key));
  }

  public MultipartStamp putMultipart(String key, byte[] bytes, Runnable beforeCompletion) {
    var upload =
        client.createMultipartUpload(
            request ->
                request
                    .bucket(bucket)
                    .key(key)
                    .contentType("image/jpeg")
                    .metadata(java.util.Map.of("sha256", ExampleEvidence.sha256(bytes))));
    var part =
        client.uploadPart(
            request -> request.bucket(bucket).key(key).uploadId(upload.uploadId()).partNumber(1),
            RequestBody.fromBytes(bytes));
    var partStoredAt = Instant.now();
    beforeCompletion.run();
    var requested = Instant.now();
    var complete =
        client.completeMultipartUpload(
            request ->
                request
                    .bucket(bucket)
                    .key(key)
                    .uploadId(upload.uploadId())
                    .ifNoneMatch("*")
                    .multipartUpload(
                        parts ->
                            parts.parts(
                                CompletedPart.builder().partNumber(1).eTag(part.eTag()).build())));
    var confirmed = Instant.now();
    var head =
        client.headObject(
            request -> request.bucket(bucket).key(key).versionId(complete.versionId()));
    return new MultipartStamp(
        head.lastModified(), partStoredAt, requested, confirmed, complete.versionId());
  }

  public record MultipartStamp(
      Instant lastModified,
      Instant partStoredAt,
      Instant requestedAt,
      Instant confirmedAt,
      String versionId) {}

  public void pause() {
    container.getDockerClient().pauseContainerCmd(container.getContainerId()).exec();
  }

  public void setEvidenceReaderEnabled(boolean enabled) throws IOException {
    mc(null, "admin", "user", enabled ? "enable" : "disable", "fixture", reader);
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
  private static String build(String target, String image, String versionArg) {
    var log = Path.of("target/minio/build-" + target + ".log").toAbsolutePath();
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
              target,
              "--build-arg",
              versionArg,
              "--tag",
              image,
              context.toString());
      var process = command.redirectErrorStream(true).redirectOutput(log.toFile()).start();
      if (!process.waitFor(15, TimeUnit.MINUTES)) {
        process.destroyForcibly();
        throw new IllegalStateException("Build do MinIO sem fim; veja " + log);
      }
      if (process.exitValue() != 0) {
        throw new IllegalStateException("Falha no build do MinIO; veja " + log);
      }
      return image;
    } catch (IOException failure) {
      throw new IllegalStateException("O build do MinIO precisa do CLI do Docker.", failure);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Build do MinIO interrompido.", interrupted);
    }
  }
}
