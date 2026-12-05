package br.edu.argos.sessions.api;

import java.util.Objects;
import java.util.UUID;

/**
 * Sessão vista de fora do módulo (SPEC-013, seção 7.1): o mínimo para o ingresso tardio, para
 * recusar operações em sessão finalizada e para resolver o dono de um recurso da sessão.
 *
 * @param teacherId {@code Usuarios.id} do professor responsável
 */
public record SessionView(UUID id, UUID teacherId, SessionState state) {

  public SessionView {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(teacherId, "teacherId");
    Objects.requireNonNull(state, "state");
  }

  public boolean isFinished() {
    return state == SessionState.FINISHED;
  }

  public boolean isInProgress() {
    return state == SessionState.IN_PROGRESS;
  }
}
