package br.edu.argos.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

/** MinIO: verifica somente as instâncias; a API ainda não possui adapter de armazenamento. */
class ResilienceConfigurationTest {

  @Test
  void circuitsAreIndependentAndRecoverWithoutRestartingTheRegistry() {
    var config = new ResilienceConfiguration();
    var registry = config.circuitBreakerRegistry(10, 5, 50, Duration.ofSeconds(10), 2);
    var retries = config.retryRegistry(3, Duration.ZERO);
    var minio = registry.circuitBreaker("minio");
    var keycloak = registry.circuitBreaker("keycloak");
    var calls = new AtomicInteger();
    for (var index = 0; index < 5; index++) {
      assertThatThrownBy(
              () ->
                  minio.executeRunnable(
                      () ->
                          retries
                              .retry("minio")
                              .executeRunnable(
                                  () -> {
                                    calls.incrementAndGet();
                                    throw new ResourceAccessException(
                                        "indisponibilidade sintética");
                                  })))
          .isInstanceOf(ResourceAccessException.class);
    }
    assertThat(calls.get()).isEqualTo(15);
    assertThat(minio.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    assertThat(keycloak.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    assertThatThrownBy(
            () ->
                minio.executeRunnable(
                    () -> retries.retry("minio").executeRunnable(calls::incrementAndGet)))
        .isInstanceOf(CallNotPermittedException.class);
    assertThat(calls.get()).isEqualTo(15);
    minio.transitionToHalfOpenState();
    minio.executeRunnable(() -> {});
    minio.executeRunnable(() -> {});
    assertThat(minio.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    keycloak.transitionToOpenState();
    assertThat(minio.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    assertThat(minio.executeSupplier(() -> "independente")).isEqualTo("independente");
  }

  @Test
  void permanentErrorsAndProgrammingErrorsAreNotRetriedOrCountedAsFailures() {
    var config = new ResilienceConfiguration();
    var circuits = config.circuitBreakerRegistry(10, 5, 50, Duration.ofSeconds(10), 2);
    var retry = config.retryRegistry(3, Duration.ZERO).retry("minio");
    var circuit = circuits.circuitBreaker("minio");
    for (var failure :
        new RuntimeException[] {
          HttpClientErrorException.create(HttpStatus.NOT_FOUND, "ausente", null, null, null),
          HttpClientErrorException.create(HttpStatus.FORBIDDEN, "negado", null, null, null),
          HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "inválido", null, null, null),
          new IllegalArgumentException("erro de programação sintético")
        }) {
      var calls = new AtomicInteger();
      assertThatThrownBy(
              () ->
                  circuit.executeRunnable(
                      () ->
                          retry.executeRunnable(
                              () -> {
                                calls.incrementAndGet();
                                throw failure;
                              })))
          .isSameAs(failure);
      assertThat(calls.get()).isEqualTo(1);
    }
    assertThat(circuit.getMetrics().getNumberOfFailedCalls()).isZero();
  }
}
