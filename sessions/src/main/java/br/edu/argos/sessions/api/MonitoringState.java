package br.edu.argos.sessions.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O que o heartbeat e a detecção de presença precisam da sessão (SPEC-014, seção 7.1, Q-03).
 *
 * @param deadline horário-limite vigente; o cliente encerra a coleta nele (RNF-24)
 * @param startedAt início, vazio antes de iniciar
 * @param endedAt fim, vazio antes de finalizar
 * @param blacklistVersion versão vigente da blacklist da sessão
 */
public record MonitoringState(
    UUID sessionId,
    SessionState state,
    Instant deadline,
    Instant startedAt,
    Instant endedAt,
    int blacklistVersion) {

  public MonitoringState {
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(deadline, "deadline");
  }

  /** O monitoramento só ocorre com a sessão em andamento (RN-06, RN-07). */
  public boolean isInProgress() {
    return state == SessionState.IN_PROGRESS;
  }
}
