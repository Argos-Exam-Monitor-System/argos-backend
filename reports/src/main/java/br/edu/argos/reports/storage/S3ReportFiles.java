package br.edu.argos.reports.storage;

import br.edu.argos.reports.domain.exceptions.ReportFileCorruptedException;
import br.edu.argos.reports.domain.exceptions.ReportFileUnavailableException;
import br.edu.argos.reports.ports.ReportFiles;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.awscore.retry.AwsRetryStrategy;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Lê o PDF no bucket de relatórios do MinIO com o usuário de leitura da API (política {@code
 * argos-api-read} da T08; SPEC-022, seção 7.10, Q-07). Acesso por caminho e região fixa, só {@code
 * GetObject}. Sem endpoint ou credenciais, a API sobe e o download responde {@code 503}.
 */
@Component
class S3ReportFiles implements ReportFiles, DisposableBean {

  private static final Logger LOG = LoggerFactory.getLogger(S3ReportFiles.class);

  private final S3Client client;
  private final String bucket;

  S3ReportFiles(
      @Value("${argos.reports.storage.endpoint:}") String endpoint,
      @Value("${argos.reports.storage.access-key:}") String accessKey,
      @Value("${argos.reports.storage.secret-key:}") String secretKey,
      @Value("${argos.reports.storage.bucket:argos-relatorios}") String bucket,
      @Value("${argos.reports.storage.timeout:PT10S}") Duration timeout) {
    this.bucket = bucket;
    if (endpoint.isBlank() || accessKey.isBlank() || secretKey.isBlank()) {
      LOG.warn("MinIO dos relatórios não configurado: o download responde 503.");
      this.client = null;
    } else {
      this.client =
          S3Client.builder()
              .endpointOverride(URI.create(endpoint))
              .region(Region.US_EAST_1)
              .forcePathStyle(true)
              .credentialsProvider(
                  StaticCredentialsProvider.create(
                      AwsBasicCredentials.create(accessKey, secretKey)))
              .httpClientBuilder(
                  UrlConnectionHttpClient.builder()
                      .connectionTimeout(timeout)
                      .socketTimeout(timeout))
              // Uma tentativa só: com o MinIO fora, o 503 sai dentro do timeout (Q-06).
              .overrideConfiguration(
                  configuration -> configuration.retryStrategy(AwsRetryStrategy.doNotRetry()))
              .build();
    }
  }

  @Override
  public byte[] read(String storageKey, long maxBytes) {
    if (client == null) {
      throw new ReportFileUnavailableException("MinIO dos relatórios não configurado.", null);
    }
    var request = GetObjectRequest.builder().bucket(bucket).key(storageKey).build();
    try (var object = client.getObject(request)) {
      var length = object.response().contentLength();
      if (length != null && length > maxBytes) {
        throw new ReportFileCorruptedException("PDF maior que o limite do download.");
      }
      return readAtMost(object, maxBytes);
    } catch (NoSuchKeyException missing) {
      LOG.error("PDF de relatório ausente no MinIO.");
      throw new ReportFileCorruptedException("PDF ausente no MinIO.");
    } catch (S3Exception refused) {
      // 404 sem o código NoSuchKey, 403 da política: o arquivo não pode ser entregue.
      LOG.error("MinIO recusou a leitura do PDF (HTTP {}).", refused.statusCode());
      throw refused.statusCode() >= 500
          ? new ReportFileUnavailableException("MinIO indisponível.", refused)
          : new ReportFileCorruptedException("PDF indisponível no MinIO.");
    } catch (SdkClientException | IOException unreachable) {
      LOG.warn("MinIO dos relatórios inalcançável ({}).", unreachable.getClass().getSimpleName());
      throw new ReportFileUnavailableException("MinIO inalcançável.", unreachable);
    } catch (SdkException failure) {
      throw new ReportFileUnavailableException("Falha ao ler o PDF no MinIO.", failure);
    }
  }

  private static byte[] readAtMost(InputStream input, long maxBytes) throws IOException {
    var bytes = input.readNBytes((int) Math.min(Integer.MAX_VALUE - 8L, maxBytes + 1));
    if (bytes.length > maxBytes) {
      throw new ReportFileCorruptedException("PDF maior que o limite do download.");
    }
    return bytes;
  }

  @Override
  public void destroy() {
    if (client != null) {
      client.close();
    }
  }
}
