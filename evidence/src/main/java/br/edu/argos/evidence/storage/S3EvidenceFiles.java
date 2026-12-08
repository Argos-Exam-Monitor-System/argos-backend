package br.edu.argos.evidence.storage;

import br.edu.argos.evidence.api.EvidenceContent.Reason;
import br.edu.argos.evidence.api.EvidenceContent.Unavailable;
import br.edu.argos.evidence.domain.EvidenceReceipt;
import br.edu.argos.evidence.ports.EvidenceFiles;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.awscore.retry.AwsRetryStrategy;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Component
class S3EvidenceFiles implements EvidenceFiles, DisposableBean {

  private final S3Client client;
  private final String bucket;
  private final CircuitBreaker circuit;
  private final Retry retry;

  S3EvidenceFiles(
      @Value("${argos.evidence.storage.endpoint:}") String endpoint,
      @Value("${argos.evidence.storage.bucket:argos-evidence}") String bucket,
      @Value("${argos.evidence.storage.access-key:}") String accessKey,
      @Value("${argos.evidence.storage.secret-key:}") String secretKey,
      @Value("${argos.resilience.connect-timeout:PT2S}") Duration connectTimeout,
      @Value("${argos.resilience.read-timeout:PT3S}") Duration readTimeout,
      CircuitBreakerRegistry circuits,
      RetryRegistry retries) {
    this.bucket = bucket;
    this.circuit = circuits.circuitBreaker("minio");
    this.retry = retries.retry("minio");
    this.client =
        endpoint.isBlank() || accessKey.isBlank() || secretKey.isBlank()
            ? null
            : S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.US_EAST_1)
                .forcePathStyle(true)
                .credentialsProvider(
                    StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .httpClientBuilder(
                    UrlConnectionHttpClient.builder()
                        .connectionTimeout(connectTimeout)
                        .socketTimeout(readTimeout))
                .overrideConfiguration(
                    config ->
                        config
                            .retryStrategy(AwsRetryStrategy.doNotRetry())
                            .apiCallTimeout(connectTimeout.plus(readTimeout)))
                .build();
  }

  @Override
  public byte[] read(String key) {
    if (client == null) {
      throw new Unavailable(Reason.STORAGE_UNAVAILABLE);
    }
    try {
      return retry.executeSupplier(() -> circuit.executeSupplier(() -> readObject(key)));
    } catch (ResourceAccessException | CallNotPermittedException failure) {
      throw new Unavailable(Reason.STORAGE_UNAVAILABLE);
    }
  }

  private byte[] readObject(String key) {
    var request = GetObjectRequest.builder().bucket(bucket).key(key).build();
    try (var object = client.getObject(request)) {
      var length = object.response().contentLength();
      if (length != null && length > EvidenceReceipt.MAX_BYTES) {
        object.abort();
        throw new Unavailable(Reason.CORRUPT);
      }
      var bytes = object.readNBytes(EvidenceReceipt.MAX_BYTES + 1);
      if (bytes.length > EvidenceReceipt.MAX_BYTES) {
        object.abort();
        throw new Unavailable(Reason.CORRUPT);
      }
      return bytes;
    } catch (S3Exception failure) {
      switch (failure.statusCode()) {
        case 429, 500, 502, 503, 504 -> throw new ResourceAccessException("MinIO indisponível.");
        default -> throw new Unavailable(Reason.CORRUPT);
      }
    } catch (SdkClientException | IOException failure) {
      throw new ResourceAccessException("Falha no transporte do MinIO.");
    }
  }

  @Override
  public void destroy() {
    if (client != null) {
      client.close();
    }
  }
}
