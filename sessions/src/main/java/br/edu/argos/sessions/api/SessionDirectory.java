package br.edu.argos.sessions.api;

import java.util.Optional;
import java.util.UUID;

/** Consulta de uma sessão pelo id, para os outros módulos (SPEC-013, seção 7.1). */
public interface SessionDirectory {

  /** Vazio quando a sessão não existe. */
  Optional<SessionView> findSession(UUID sessionId);
}
