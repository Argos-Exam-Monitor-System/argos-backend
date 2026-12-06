package br.edu.argos.config;

import br.edu.argos.auth.api.Role;
import br.edu.argos.auth.api.SessionOwnerLookup;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

/**
 * Cadeias de segurança HTTP (SPEC-007, seção 7.4), em ordem: documentação, reserva de relatório
 * (T48, em {@code ReportReservationSecurityConfiguration}), chave pública (SPEC-014), rotas
 * fechadas, API e padrão.
 */
@Configuration(proxyBeanMethods = false)
class HttpSecurityConfiguration {

  static final String JWKS_PATH = "/.well-known/jwks.json";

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

  /**
   * Chave pública da API (SPEC-014, seção 7.7): {@code GET /.well-known/jwks.json} é público, sem
   * leitura do header Authorization. Qualquer outro método na rota é negado.
   */
  @Bean
  @Order(3)
  SecurityFilterChain publicKeysSecurityFilterChain(HttpSecurity http, ProblemResponses problems)
      throws Exception {
    http.securityMatcher(JWKS_PATH)
        .authorizeHttpRequests(
            requests -> requests.requestMatchers(HttpMethod.GET).permitAll().anyRequest().denyAll())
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

  /**
   * Rotas internas (API key da T51) e o resto de {@code /.well-known}: fechadas para todos. O
   * header Authorization não é lido, então o JWT nunca vale nelas (Q-01 da SPEC-007).
   */
  @Bean
  @Order(4)
  SecurityFilterChain closedRoutesSecurityFilterChain(HttpSecurity http, ProblemResponses problems)
      throws Exception {
    http.securityMatcher("/api/v1/internal/**", "/.well-known/**")
        .authorizeHttpRequests(requests -> requests.anyRequest().denyAll())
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

  /**
   * API: Bearer JWT do Keycloak e a matriz de {@link ApiAccessRules}. Sem sessão HTTP e sem CSRF,
   * porque o token vai no header e não em cookie (Q-05 da SPEC-007).
   */
  @Bean
  @Order(5)
  SecurityFilterChain apiSecurityFilterChain(
      HttpSecurity http,
      JwtAuthenticationConverter jwtAuthenticationConverter,
      ObjectProvider<SessionOwnerLookup> sessionOwnerLookups,
      RoleHierarchy roleHierarchy,
      ProblemResponses problems)
      throws Exception {
    var sessionAccess =
        new SessionAccess(sessionOwnerLookups.orderedStream().toList(), roleHierarchy);
    http.securityMatcher("/api/**")
        .authorizeHttpRequests(
            requests -> {
              ApiAccessRules.RULES.forEach(rule -> authorize(requests, rule, sessionAccess));
              requests.anyRequest().denyAll();
            })
        .oauth2ResourceServer(
            resourceServer ->
                resourceServer
                    .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                    .authenticationEntryPoint(problems)
                    .accessDeniedHandler(problems)
                    .withObjectPostProcessor(
                        new ObjectPostProcessor<BearerTokenAuthenticationFilter>() {
                          @Override
                          public <O extends BearerTokenAuthenticationFilter> O postProcess(
                              O filter) {
                            // O padrão relança a falha do Keycloak, que viraria um 403 no /error.
                            filter.setAuthenticationFailureHandler(problems);
                            return filter;
                          }
                        }))
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(problems).accessDeniedHandler(problems));
    return http.build();
  }

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    // Fora da API e da documentação, somente o health é público.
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

  private static void authorize(
      AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
          requests,
      ApiAccessRules.Rule rule,
      SessionAccess sessionAccess) {
    var route = requests.requestMatchers(rule.method(), rule.path());
    switch (rule.access()) {
      case PARTICIPANT -> route.hasAuthority(Role.PARTICIPANTE.authority());
      case DASHBOARD -> route.hasAuthority(Role.PROFESSOR.authority());
      case COORDINATION -> route.hasAuthority(Role.COORDENADOR.authority());
      case SESSION_READ -> route.access(sessionAccess.read(rule.resource()));
      case SESSION_CONDUCT -> route.access(sessionAccess.conduct(rule.resource()));
    }
  }
}
