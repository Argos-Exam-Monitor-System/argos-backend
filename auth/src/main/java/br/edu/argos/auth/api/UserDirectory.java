package br.edu.argos.auth.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Usuários do ARGOS na tabela {@code Usuarios} (SPEC-010, seção 7.4). Os módulos guardam o {@code
 * Usuarios.id} como autor ou responsável, e não o {@code sub} do token.
 */
public interface UserDirectory {

  /**
   * Usuário da requisição atual, registrado em {@code Usuarios} no primeiro acesso com o {@code
   * sub}, a matrícula e o nome do token. Vazio quando não há usuário autenticado, quando o token
   * não traz uma matrícula válida ou quando a matrícula já pertence a outro {@code sub}.
   */
  Optional<UserSummary> registerCurrentUser();

  /** Usuários encontrados entre os ids pedidos; os ids inexistentes ficam de fora. */
  Map<UUID, UserSummary> findByIds(Collection<UUID> ids);
}
