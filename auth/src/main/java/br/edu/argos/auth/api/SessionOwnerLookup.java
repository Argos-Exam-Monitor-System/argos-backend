package br.edu.argos.auth.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Responde quem é o dono da sessão de um recurso (SPEC-007, seção 7.6). O módulo dono de cada
 * {@link SessionResource} registra uma implementação como bean. Sem implementação para o tipo, as
 * rotas que dependem dele negam o acesso a todos (falha fechado); duas implementações para o mesmo
 * tipo impedem a aplicação de subir.
 */
public interface SessionOwnerLookup {

  /** Tipo de recurso que esta implementação resolve. */
  SessionResource resource();

  /**
   * {@code sub} do professor dono da sessão do recurso ({@code Usuarios.identity_subject} de {@code
   * SessoesAvaliacao.professor_id}), ou vazio quando o recurso não existe. Recurso inexistente
   * segue para o handler, que responde 404.
   */
  Optional<String> findOwnerSubject(UUID resourceId);
}
