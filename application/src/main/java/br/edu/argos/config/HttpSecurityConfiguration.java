package br.edu.argos.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

@Configuration(proxyBeanMethods = false)
class HttpSecurityConfiguration {

  /**
   * Documentação OpenAPI (SPEC-006). Só existe quando o springdoc está ligado, o que acontece
   * apenas no profile local. Libera leitura e nega qualquer outro método.
   */
  @Bean
  @Order(1)
  @ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
  SecurityFilterChain apiDocumentationSecurityFilterChain(HttpSecurity http) throws Exception {
    http.securityMatcher("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**")
        .authorizeHttpRequests(
            requests -> requests.requestMatchers(HttpMethod.GET).permitAll().anyRequest().denyAll())
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.FORBIDDEN)));
    return http.build();
  }

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    // A liberação de operações de negócio depende da futura integração IAM/SUAP.
    http.authorizeHttpRequests(
            requests ->
                requests
                    .requestMatchers("/actuator/health", "/actuator/health/**")
                    .permitAll()
                    .anyRequest()
                    .denyAll())
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.FORBIDDEN)));
    // CSRF e os headers de proteção permanecem com os padrões do Spring Security.
    return http.build();
  }
}
