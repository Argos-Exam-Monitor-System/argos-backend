package br.edu.argos.auth.api;

import java.util.Collection;
import java.util.List;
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

  /**
   * Usuário da requisição atual, se já registrado, sem registrá-lo. As leituras usam este método
   * (SPEC-011, seção 7.2).
   */
  Optional<UserSummary> findCurrentUser();

  /** {@code identity_subject} do usuário, para resolver o dono de uma sessão (SPEC-011). */
  Optional<String> findSubject(UUID id);

  /** IDs de usuários cujo nome contém o trecho literal, ignorando maiúsculas e minúsculas. */
  List<UUID> findIdsByName(String name);

  /** Usuários encontrados entre os ids pedidos; os ids inexistentes ficam de fora. */
  Map<UUID, UserSummary> findByIds(Collection<UUID> ids);

  /**
   * Usuários encontrados entre os ids pedidos, com a matrícula (SPEC-013); os ids inexistentes
   * ficam de fora.
   */
  Map<UUID, UserProfile> findProfilesByIds(Collection<UUID> ids);
}
