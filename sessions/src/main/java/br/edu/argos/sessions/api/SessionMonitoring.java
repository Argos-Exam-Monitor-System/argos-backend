package br.edu.argos.sessions.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Estado da sessão para o heartbeat e a presença (SPEC-014, seção 7.1, Q-03). */
public interface SessionMonitoring {

  /** Vazio quando a sessão não existe. */
  Optional<MonitoringState> findMonitoringState(UUID sessionId);

  /** Sessões em andamento, candidatas à detecção de presença (RN-06). */
  List<MonitoringState> findInProgressSessions();

  /**
   * Versão vigente da blacklist, assinada. A versão ainda sem assinatura (SPEC-011, P-01), ou com
   * assinatura que não confere com a chave atual, é assinada e gravada agora (SPEC-014, Q-09).
   * Vazio quando a sessão não existe.
   */
  Optional<SignedBlacklist> findSignedBlacklist(UUID sessionId);
}
