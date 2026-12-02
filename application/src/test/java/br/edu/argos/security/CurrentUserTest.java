package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.auth.api.AuthenticatedUser;
import br.edu.argos.auth.api.CurrentUser;
import br.edu.argos.auth.api.Role;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.ExampleSessionOwners;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestUsers;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

/**
 * Usuário autenticado exposto em {@code auth :: api} (SPEC-007, seção 7.3; CA-04 e CA-11). O token
 * passa pelo decoder e pelo conversor de produção.
 */
@Import(ExampleSessionOwners.class)
class CurrentUserTest extends ApiHttpTest {

  @Autowired private JwtDecoder decoder;
  @Autowired private JwtAuthenticationConverter converter;
  @Autowired private CurrentUser currentUser;

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void isEmptyWithoutAuthentication() {
    assertThat(currentUser.get()).isEmpty();
  }

  @Test
  void exposesSubjectRegistrationAndRoles() {
    var user =
        authenticate(
            FakeIssuer.shared()
                .accessToken(
                    TestUsers.PROFESSOR_A, TestUsers.PROFESSOR_A_REGISTRATION, "professor"));

    assertThat(user.subject()).isEqualTo(TestUsers.PROFESSOR_A);
    assertThat(user.registration()).isEqualTo(TestUsers.PROFESSOR_A_REGISTRATION);
    assertThat(user.roles()).containsExactly(Role.PROFESSOR);
  }

  @Test
  void givesTheCoordinatorTheProfessorRoleThroughTheHierarchy() {
    var user =
        authenticate(
            FakeIssuer.shared()
                .accessToken(
                    TestUsers.COORDINATOR, TestUsers.COORDINATOR_REGISTRATION, "coordenador"));

    assertThat(user.roles()).containsExactlyInAnyOrder(Role.COORDENADOR, Role.PROFESSOR);
    assertThat(user.hasRole(Role.PROFESSOR)).isTrue();
  }

  @Test
  void keepsOnlyTheArgosRolesAsAuthorities() {
    var token =
        FakeIssuer.shared()
            .accessToken(
                claims ->
                    claims
                        .claim(
                            "realm_access",
                            Map.of(
                                "roles",
                                List.of(
                                    "participante",
                                    "Professor",
                                    "admin",
                                    FakeIssuer.DEFAULT_ROLES,
                                    "offline_access",
                                    "uma_authorization")))
                        .claim("resource_access", Map.of("account", Map.of("roles", List.of("x"))))
                        .claim("scope", "openid profile professor"));
    var authentication = converter.convert(decoder.decode(token));

    // O Spring Security 7 acrescenta o fator FACTOR_BEARER, que não é papel.
    assertThat(authentication.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .filteredOn(authority -> !authority.startsWith("FACTOR_"))
        .containsExactly("ROLE_PARTICIPANTE");
  }

  @Test
  void hasNoRoleWhenTheRealmClaimIsMissingOrMalformed() {
    var missing =
        authenticate(FakeIssuer.shared().accessToken(claims -> claims.claim("realm_access", null)));
    var malformed =
        authenticate(
            FakeIssuer.shared()
                .accessToken(claims -> claims.claim("realm_access", Map.of("roles", "professor"))));

    assertThat(missing.roles()).isEmpty();
    assertThat(malformed.roles()).isEmpty();
  }

  @Test
  void acceptsTheMissingRegistrationClaim() {
    var user =
        authenticate(FakeIssuer.shared().accessToken(TestUsers.PROFESSOR_B, null, "professor"));

    assertThat(user.registration()).isNull();
    assertThat(user.registrationIfPresent()).isEmpty();
  }

  private AuthenticatedUser authenticate(String token) {
    var authentication = converter.convert(decoder.decode(token));
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(authentication);
    SecurityContextHolder.setContext(context);
    return currentUser.get().orElseThrow();
  }
}
