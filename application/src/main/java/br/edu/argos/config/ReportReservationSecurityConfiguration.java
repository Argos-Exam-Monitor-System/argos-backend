package br.edu.argos.config;

import br.edu.argos.contract.internal.ReportReservationController;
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
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

@Configuration(proxyBeanMethods = false)
class ReportReservationSecurityConfiguration {

  @Bean
  @Order(2)
  SecurityFilterChain reportReservationSecurityFilterChain(
      HttpSecurity http,
      ProblemResponses problems,
      @Value("${ARGOS_REPORT_RESERVATION_API_KEY:}") String configuredKey)
      throws Exception {
    var paths = PathPatternRequestMatcher.withDefaults();
    var base = ReportReservationController.BASE;
    var routes =
        new OrRequestMatcher(
            paths.matcher(HttpMethod.POST, base + "/acquire"),
            paths.matcher(HttpMethod.POST, base + "/renew"),
            paths.matcher(HttpMethod.POST, base + "/release"),
            paths.matcher(HttpMethod.GET, base + "/finalization"),
            paths.matcher(HttpMethod.POST, base + "/finalization"),
            paths.matcher(HttpMethod.POST, base + "/ready"),
            paths.matcher(HttpMethod.POST, base + "/failed"));
    boolean configured = !configuredKey.isBlank();
    byte[] expected = configuredKey.getBytes(StandardCharsets.UTF_8);
    http.securityMatcher(routes)
        .authorizeHttpRequests(
            requests ->
                requests
                    .anyRequest()
                    .access(
                        (authentication, context) -> {
                          var keys = context.getRequest().getHeaders("X-API-Key");
                          var supplied = keys.hasMoreElements() ? keys.nextElement() : "";
                          return new AuthorizationDecision(
                              configured
                                  && !keys.hasMoreElements()
                                  && MessageDigest.isEqual(
                                      expected, supplied.getBytes(StandardCharsets.UTF_8)));
                        }))
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(
                    (request, response, failure) ->
                        problems.reportReservationKeyRequired(request, response, configured)));
    return http.build();
  }
}
