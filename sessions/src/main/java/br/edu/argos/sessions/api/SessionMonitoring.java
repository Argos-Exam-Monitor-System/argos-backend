package br.edu.argos.sessions.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Estado da sessão para o heartbeat e a presença (SPEC-014, seção 7.1, Q-03) e versões da blacklist
 * para a reaplicação no consumo dos eventos (SPEC-015, seção 7.10).
 */
public interface SessionMonitoring {

  /** Vazio quando a sessão não existe. */
  Optional<MonitoringState> findMonitoringState(UUID sessionId);

  /** Encerramento efetivo sob o mesmo lock usado no fechamento da sessão. */
  Optional<Instant> lockSessionEnd(UUID sessionId);

  /** Sessões em andamento, candidatas à detecção de presença (RN-06). */
  List<MonitoringState> findInProgressSessions();

  /**
   * Versão vigente da blacklist, assinada. A versão ainda sem assinatura (SPEC-011, P-01), ou com
   * assinatura que não confere com a chave atual, é assinada e gravada agora (SPEC-014, Q-09).
   * Vazio quando a sessão não existe.
   */
  Optional<SignedBlacklist> findSignedBlacklist(UUID sessionId);

  /**
   * Itens de uma versão da blacklist da sessão (RF-39; SPEC-015, seção 7.10). Vazio quando a sessão
   * ou a versão não existem.
   */
  Optional<SessionBlacklist> findBlacklistVersion(UUID sessionId, int version);
}
