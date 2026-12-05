package br.edu.argos.auth.api;

import java.util.Objects;
import java.util.UUID;

/**
 * Usuário registrado com a matrícula, para identificar o participante ao professor (RF-04, RF-20;
 * SPEC-013, seção 7.1).
 *
 * @param id {@code Usuarios.id}
 * @param registration {@code Usuarios.matricula}
 * @param name {@code Usuarios.nome_completo}
 */
public record UserProfile(UUID id, String registration, String name) {

  public UserProfile {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(registration, "registration");
    Objects.requireNonNull(name, "name");
  }
}
