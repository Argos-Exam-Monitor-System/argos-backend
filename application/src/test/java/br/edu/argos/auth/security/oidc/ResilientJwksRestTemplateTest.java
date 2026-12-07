package br.edu.argos.auth.security.oidc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;

class ResilientJwksRestTemplateTest {

  @Test
  void readTimeoutBoundsEachAttemptAndRecordsOneLogicalFailure() throws Exception {
    var received = new AtomicInteger();
    var release = new CountDownLatch(1);
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
      server.setExecutor(executor);
      server.createContext(
          "/certs",
          exchange -> {
            received.incrementAndGet();
            try {
              release.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
              Thread.currentThread().interrupt();
            } finally {
              exchange.close();
            }
          });
      server.start();
      try {
        var circuit = CircuitBreaker.of("keycloak", CircuitBreakerConfig.ofDefaults());
        var retry =
            Retry.of(
                "keycloak",
                RetryConfig.custom()
                    .maxAttempts(3)
                    .waitDuration(Duration.ZERO)
                    .retryOnException(ResourceAccessException.class::isInstance)
                    .build());
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(200));
        factory.setReadTimeout(Duration.ofMillis(200));
        var rest = new ResilientJwksRestTemplate(factory, circuit, retry);
        assertThatThrownBy(
                () ->
                    rest.getForObject(
                        "http://127.0.0.1:" + server.getAddress().getPort() + "/certs",
                        String.class))
            .isInstanceOf(ResourceAccessException.class)
            .hasRootCauseInstanceOf(java.net.SocketTimeoutException.class);
        assertThat(received.get()).isEqualTo(3);
        assertThat(circuit.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
      } finally {
        release.countDown();
        server.stop(0);
      }
    }
  }
}
