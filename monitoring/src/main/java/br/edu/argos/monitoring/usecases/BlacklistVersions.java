package br.edu.argos.monitoring.usecases;

import br.edu.argos.monitoring.domain.Blacklist;
import br.edu.argos.sessions.api.MonitoringState;
import br.edu.argos.sessions.api.SessionMonitoring;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Versões da blacklist das sessões para a reaplicação (RF-39; SPEC-015, seção 7.10). As versões são
 * imutáveis (PT-PD-08), então ficam em cache por sessão e versão; a versão vigente é lida a cada
 * vez, porque muda.
 */
@Component
class BlacklistVersions {

  private static final int MAX_CACHED = 512;

  private final SessionMonitoring sessions;
  private final Map<Key, Blacklist> cache = new ConcurrentHashMap<>();

  BlacklistVersions(SessionMonitoring sessions) {
    this.sessions = sessions;
  }

  /**
   * Versão informada no evento; ausente, zero ou inexistente na sessão, a vigente (Q-08).
   *
   * @throws IllegalStateException se a sessão não tiver a versão vigente
   */
  Blacklist forEvent(UUID sessionId, Integer version) {
    if (version != null && version > 0) {
      var informed = load(sessionId, version);
      if (informed.isPresent()) {
        return informed.get();
      }
    }
    var current =
        sessions
            .findMonitoringState(sessionId)
            .map(MonitoringState::blacklistVersion)
            .orElseThrow(() -> new IllegalStateException("Sessão do lote inexistente."));
    return load(sessionId, current)
        .orElseThrow(() -> new IllegalStateException("Versão vigente da blacklist ausente."));
  }

  private Optional<Blacklist> load(UUID sessionId, int version) {
    var key = new Key(sessionId, version);
    var cached = cache.get(key);
    if (cached != null) {
      return Optional.of(cached);
    }
    var loaded =
        sessions
            .findBlacklistVersion(sessionId, version)
            .map(blacklist -> Blacklist.parse(blacklist.itemsJson()));
    loaded.ifPresent(
        blacklist -> {
          if (cache.size() >= MAX_CACHED) {
            cache.clear();
          }
          cache.put(key, blacklist);
        });
    return loaded;
  }

  private record Key(UUID sessionId, int version) {}
}
