package br.edu.argos.auth.api;

import java.time.Instant;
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
 * @param expiresAt claim {@code exp} do token; {@code null} quando ausente. O stream da sessão
 *     termina nele (SPEC-018, P-03)
 */
public record AuthenticatedUser(
    String subject, String registration, Set<Role> roles, String name, Instant expiresAt) {

  public AuthenticatedUser {
    Objects.requireNonNull(subject, "subject");
    roles = roles == null || roles.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(roles));
  }

  /** Usuário sem a claim {@code exp}, como na SPEC-010. */
  public AuthenticatedUser(String subject, String registration, Set<Role> roles, String name) {
    this(subject, registration, roles, name, null);
  }

  /** Usuário sem a claim {@code name}, como na SPEC-007. */
  public AuthenticatedUser(String subject, String registration, Set<Role> roles) {
    this(subject, registration, roles, null, null);
  }

  public Optional<String> registrationIfPresent() {
    return Optional.ofNullable(registration);
  }

  public Optional<String> nameIfPresent() {
    return Optional.ofNullable(name);
  }

  public Optional<Instant> expiresAtIfPresent() {
    return Optional.ofNullable(expiresAt);
  }

  public boolean hasRole(Role role) {
    return roles.contains(role);
  }
}
