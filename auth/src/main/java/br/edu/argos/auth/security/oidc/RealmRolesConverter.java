package br.edu.argos.auth.security.oidc;

import br.edu.argos.auth.api.Role;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Converte {@code realm_access.roles} nas authorities dos papéis do ARGOS (SPEC-007, seção 7.3). Os
 * demais papéis do realm, {@code resource_access} e {@code scope} são ignorados; claim ausente ou
 * malformada não gera authority.
 */
final class RealmRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

  static final String REALM_ACCESS_CLAIM = "realm_access";
  static final String ROLES = "roles";

  @Override
  public Collection<GrantedAuthority> convert(Jwt jwt) {
    if (!(jwt.getClaims().get(REALM_ACCESS_CLAIM) instanceof Map<?, ?> realmAccess)
        || !(realmAccess.get(ROLES) instanceof Collection<?> roles)) {
      return List.of();
    }
    return roles.stream()
        .filter(String.class::isInstance)
        .map(String.class::cast)
        .map(Role::fromKeycloakName)
        .flatMap(Optional::stream)
        .distinct()
        .<GrantedAuthority>map(role -> new SimpleGrantedAuthority(role.authority()))
        .toList();
  }
}
