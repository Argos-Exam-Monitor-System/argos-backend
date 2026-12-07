package br.edu.argos.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** Scrape independente do Keycloak, com chave própria ou loopback explicitamente habilitado. */
@Configuration(proxyBeanMethods = false)
class MetricsSecurityConfiguration {

  @Bean
  @Order(0)
  SecurityFilterChain metricsSecurityFilterChain(
      HttpSecurity http,
      ProblemResponses problems,
      @Value("${argos.metrics.api-key:}") String apiKey,
      @Value("${argos.metrics.allow-loopback:false}") boolean allowLoopback) {
    var expected = apiKey.getBytes(StandardCharsets.UTF_8);
    http.securityMatcher("/actuator/prometheus")
        .authorizeHttpRequests(
            requests ->
                requests
                    .requestMatchers(HttpMethod.GET)
                    .access(
                        (authentication, context) -> {
                          var request = context.getRequest();
                          var address = request.getRemoteAddr();
                          var local =
                              allowLoopback
                                  && ("127.0.0.1".equals(address)
                                      || "0:0:0:0:0:0:0:1".equals(address)
                                      || "::1".equals(address));
                          var supplied = request.getHeader("X-API-Key");
                          var authorized =
                              expected.length > 0
                                  && supplied != null
                                  && MessageDigest.isEqual(
                                      expected, supplied.getBytes(StandardCharsets.UTF_8));
                          return new AuthorizationDecision(local || authorized);
                        })
                    .anyRequest()
                    .denyAll())
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            exceptions ->
                exceptions
                    .authenticationEntryPoint(problems::forbidden)
                    .accessDeniedHandler(problems::forbidden));
    return http.build();
  }
}
