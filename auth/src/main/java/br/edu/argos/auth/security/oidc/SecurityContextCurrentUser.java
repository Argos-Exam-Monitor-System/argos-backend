package br.edu.argos.auth.security.oidc;

import br.edu.argos.auth.api.AuthenticatedUser;
import br.edu.argos.auth.api.CurrentUser;
import br.edu.argos.auth.api.Role;
import java.util.EnumSet;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Lê o usuário do token validado no contexto do Spring Security (SPEC-007, seção 7.3). */
final class SecurityContextCurrentUser implements CurrentUser {

  static final String REGISTRATION_CLAIM = "matricula";
  static final String NAME_CLAIM = "name";

  private final RoleHierarchy roleHierarchy;

  SecurityContextCurrentUser(RoleHierarchy roleHierarchy) {
    this.roleHierarchy = roleHierarchy;
  }

  @Override
  public Optional<AuthenticatedUser> get() {
    var authentication =
        SecurityContextHolder.getContextHolderStrategy().getContext().getAuthentication();
    if (!(authentication instanceof JwtAuthenticationToken token) || !token.isAuthenticated()) {
      return Optional.empty();
    }
    var roles =
        roleHierarchy.getReachableGrantedAuthorities(token.getAuthorities()).stream()
            .map(GrantedAuthority::getAuthority)
            .map(Role::fromAuthority)
            .flatMap(Optional::stream)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(Role.class)));
    return Optional.of(
        new AuthenticatedUser(
            token.getName(),
            token.getToken().getClaimAsString(REGISTRATION_CLAIM),
            roles,
            textClaim(token, NAME_CLAIM),
            token.getToken().getExpiresAt()));
  }

  /** Claim textual; outro tipo de valor é tratado como ausente (SPEC-010). */
  private static String textClaim(JwtAuthenticationToken token, String claim) {
    return token.getToken().getClaims().get(claim) instanceof String value ? value : null;
  }
}
