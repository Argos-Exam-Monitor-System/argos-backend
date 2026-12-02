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
 */
public record AuthenticatedUser(String subject, String registration, Set<Role> roles) {

  public AuthenticatedUser {
    Objects.requireNonNull(subject, "subject");
    roles = roles == null || roles.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(roles));
  }

  public Optional<String> registrationIfPresent() {
    return Optional.ofNullable(registration);
  }

  public boolean hasRole(Role role) {
    return roles.contains(role);
  }
}
