package br.edu.argos.participation.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Contexto de uma conexão sem usuário atual, para o consumo da fila e a conferência das lacunas
 * (SPEC-015, seções 7.5 e 7.9). A autorização é da rota (CT-094).
 */
public interface EventSourceDirectory {

  /** Vazio quando a conexão, a participação ou a sessão não existem. */
  Optional<EventSource> find(UUID connectionId);
}
