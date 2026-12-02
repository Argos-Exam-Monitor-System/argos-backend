package br.edu.argos.auth.security.oidc;

import br.edu.argos.auth.api.CurrentUser;
import br.edu.argos.auth.api.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

/**
 * Integração com o Keycloak (SPEC-007, seções 7.2 e 7.3). O emissor vem de {@code
 * spring.security.oauth2.resourceserver.jwt.issuer-uri}; a cadeia HTTP fica no {@code application}.
 */
@Configuration(proxyBeanMethods = false)
class KeycloakSecurityConfiguration {

  @Bean
  JwtDecoder jwtDecoder(
      @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuerUri) {
    return new IssuerJwtDecoder(issuerUri);
  }

  @Bean
  JwtAuthenticationConverter jwtAuthenticationConverter() {
    var converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(new RealmRolesConverter());
    converter.setPrincipalClaimName(JwtClaimNames.SUB);
    return converter;
  }

  /** O coordenador mantém as funções do professor (RN-23). */
  @Bean
  static RoleHierarchy roleHierarchy() {
    return RoleHierarchyImpl.withRolePrefix("")
        .role(Role.COORDENADOR.authority())
        .implies(Role.PROFESSOR.authority())
        .build();
  }

  @Bean
  CurrentUser currentUser(RoleHierarchy roleHierarchy) {
    return new SecurityContextCurrentUser(roleHierarchy);
  }
}
