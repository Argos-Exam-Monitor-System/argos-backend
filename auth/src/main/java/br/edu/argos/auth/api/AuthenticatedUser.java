package br.edu.argos.auth.api;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Usuário do token validado (SPEC-007, seção 7.3).
 *
 * @param subject claim {@code sub}; é o {@code Usuarios.identity_subject} do DER
 * @param registration claim {@code matricula}, provisória no realm; {@code null} quando ausente
 * @param roles papéis efetivos: o coordenador também tem {@link Role#PROFESSOR}
 * @param name claim {@code name} do Keycloak; {@code null} quando ausente (SPEC-010)
 */
public record AuthenticatedUser(String subject, String registration, Set<Role> roles, String name) {

  public AuthenticatedUser {
    Objects.requireNonNull(subject, "subject");
    roles = roles == null || roles.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(roles));
  }

  /** Usuário sem a claim {@code name}, como na SPEC-007. */
  public AuthenticatedUser(String subject, String registration, Set<Role> roles) {
    this(subject, registration, roles, null);
  }

  public Optional<String> registrationIfPresent() {
    return Optional.ofNullable(registration);
  }

  public Optional<String> nameIfPresent() {
    return Optional.ofNullable(name);
  }

  public boolean hasRole(Role role) {
    return roles.contains(role);
  }
}
