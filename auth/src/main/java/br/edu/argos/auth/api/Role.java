package br.edu.argos.auth.api;

import java.util.Arrays;
import java.util.Optional;

/**
 * Papéis de negócio do ARGOS (SPEC-007, seção 7.3). Vêm de {@code realm_access.roles} do token do
 * Keycloak; os demais papéis do realm são ignorados.
 */
public enum Role {
  PROFESSOR("professor"),
  /** Mantém todas as funções do professor (RN-23). */
  COORDENADOR("coordenador"),
  PARTICIPANTE("participante");

  private static final String AUTHORITY_PREFIX = "ROLE_";

  private final String keycloakName;

  Role(String keycloakName) {
    this.keycloakName = keycloakName;
  }

  /** Nome do papel de realm no Keycloak. */
  public String keycloakName() {
    return keycloakName;
  }

  /** Authority do Spring Security, por exemplo {@code ROLE_PROFESSOR}. */
  public String authority() {
    return AUTHORITY_PREFIX + name();
  }

  public static Optional<Role> fromKeycloakName(String name) {
    return Arrays.stream(values()).filter(role -> role.keycloakName.equals(name)).findFirst();
  }

  public static Optional<Role> fromAuthority(String authority) {
    return Arrays.stream(values()).filter(role -> role.authority().equals(authority)).findFirst();
  }
}
