package br.edu.argos.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration(proxyBeanMethods = false)
class ReportDataSecurityConfiguration {

  @Bean
  @Order(0)
  SecurityFilterChain reportDataSecurityFilterChain(
      HttpSecurity http,
      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver,
      @Value("${ARGOS_REPORT_DATA_API_KEY:}") String dataKey,
      @Value("${ARGOS_REPORT_RESERVATION_API_KEY:}") String reservationKey)
      throws Exception {
    var paths = PathPatternRequestMatcher.withDefaults();
    boolean configured = !dataKey.isBlank() && !dataKey.equals(reservationKey);
    byte[] expected = dataKey.getBytes(StandardCharsets.UTF_8);
    http.securityMatcher(
            new OrRequestMatcher(
                paths.matcher(HttpMethod.GET, "/api/v1/internal/sessions/{id}/report-data"),
                paths.matcher(
                    HttpMethod.GET,
                    "/api/v1/internal/sessions/{id}/participations/{participationId}/report-data")))
        .authorizeHttpRequests(
            requests ->
                requests
                    .anyRequest()
                    .access(
                        (authentication, context) -> {
                          var headers = context.getRequest().getHeaders("X-API-Key");
                          var key = headers.hasMoreElements() ? headers.nextElement() : "";
                          return new AuthorizationDecision(
                              configured
                                  && !headers.hasMoreElements()
                                  && MessageDigest.isEqual(
                                      expected, key.getBytes(StandardCharsets.UTF_8)));
                        }))
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(
                    (request, response, failure) -> {
                      var problem =
                          configured ? ApiProblem.UNAUTHORIZED : ApiProblem.SERVICE_UNAVAILABLE;
                      if (configured) {
                        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "ApiKey");
                      } else {
                        response.setHeader(HttpHeaders.RETRY_AFTER, "10");
                      }
                      var error =
                          new ErrorResponseException(
                              problem.status(), problem.toProblemDetail(), null);
                      if (resolver.resolveException(request, response, null, error) == null) {
                        response.sendError(problem.status().value());
                      }
                    }));
    return http.build();
  }
}
