package br.edu.argos.auth.api;

import java.util.Objects;
import java.util.UUID;

/**
 * Usuário registrado, com o mínimo para exibição (SPEC-010, seção 7.4).
 *
 * @param id {@code Usuarios.id}
 * @param name {@code Usuarios.nome_completo}
 */
public record UserSummary(UUID id, String name) {

  public UserSummary {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(name, "name");
  }
}
