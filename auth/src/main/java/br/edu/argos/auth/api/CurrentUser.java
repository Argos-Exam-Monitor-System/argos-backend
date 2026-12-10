package br.edu.argos.auth.api;

import java.util.Optional;

/** Usuário que fez a requisição atual (SPEC-007, seção 7.3). */
public interface CurrentUser {

  /** Vazio quando a requisição não tem um token válido. */
  Optional<AuthenticatedUser> get();
}
