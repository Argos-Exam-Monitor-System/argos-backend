package br.edu.argos.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.micrometer.tagged.TaggedCircuitBreakerMetrics;
import io.github.resilience4j.micrometer.tagged.TaggedRetryMetrics;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;

/** Resilience4j core: sem starter/AOP e sem dependência da versão do Spring Boot. */
@Configuration(proxyBeanMethods = false)
class ResilienceConfiguration {

  @Bean
  CircuitBreakerRegistry circuitBreakerRegistry(
      @Value("${argos.resilience.sliding-window-size:10}") int window,
      @Value("${argos.resilience.minimum-number-of-calls:5}") int minimum,
      @Value("${argos.resilience.failure-rate-threshold:50}") float threshold,
      @Value("${argos.resilience.wait-duration-in-open-state:PT10S}") Duration openWait,
      @Value("${argos.resilience.permitted-calls-in-half-open-state:2}") int halfOpen) {
    var config =
        CircuitBreakerConfig.custom()
            .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
            .slidingWindowSize(window)
            .minimumNumberOfCalls(minimum)
            .failureRateThreshold(threshold)
            .waitDurationInOpenState(openWait)
            .permittedNumberOfCallsInHalfOpenState(halfOpen)
            .recordException(ResilienceConfiguration::transientFailure)
            .ignoreException(failure -> !transientFailure(failure))
            .build();
    var registry = CircuitBreakerRegistry.of(config);
    List.of("minio", "keycloak").forEach(registry::circuitBreaker);
    return registry;
  }

  @Bean
  RetryRegistry retryRegistry(
      @Value("${argos.resilience.max-attempts:2}") int attempts,
      @Value("${argos.resilience.retry-wait-duration:PT0.2S}") Duration wait) {
    var config =
        RetryConfig.custom()
            .maxAttempts(attempts)
            .waitDuration(wait)
            .retryOnException(ResilienceConfiguration::transientFailure)
            .build();
    var registry = RetryRegistry.of(config);
    List.of("minio", "keycloak").forEach(registry::retry);
    return registry;
  }

  @Bean
  MeterBinder circuitBreakerMetrics(CircuitBreakerRegistry registry) {
    return TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(registry);
  }

  @Bean
  MeterBinder retryMetrics(RetryRegistry registry) {
    return TaggedRetryMetrics.ofRetryRegistry(registry);
  }

  private static boolean transientFailure(Throwable failure) {
    if (failure instanceof ResourceAccessException) {
      return true;
    }
    if (failure instanceof HttpStatusCodeException http) {
      return switch (http.getStatusCode().value()) {
        case 429, 500, 502, 503, 504 -> true;
        default -> false;
      };
    }
    return false;
  }
}
