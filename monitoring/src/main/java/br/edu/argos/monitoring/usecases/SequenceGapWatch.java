package br.edu.argos.monitoring.usecases;

import br.edu.argos.monitoring.domain.SequenceGap;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Conexões vigiadas pela conferência das lacunas e o instante em que cada lacuna foi vista pela
 * primeira vez nesta instância (SPEC-015, P-04). A lacuna só é sinalizada depois de ficar aberta
 * pelo prazo de tolerância, contado a partir do momento em que apareceu no banco, e não do {@code
 * recebido_em}: um lote parado na fila ou numa retentativa não vira alerta falso (MQ-003, MQ-005).
 */
@Component
class SequenceGapWatch {

  private final Map<UUID, Instant> lastProcessed = new ConcurrentHashMap<>();
  private final Map<UUID, Map<SequenceGap, Instant>> firstSeen = new ConcurrentHashMap<>();
  private volatile boolean seeded;

  /** Um lote da conexão acabou de ser gravado. */
  void processed(UUID connectionId, Instant at) {
    lastProcessed.merge(
        connectionId, at, (current, next) -> next.isAfter(current) ? next : current);
  }

  boolean needsSeed() {
    return !seeded;
  }

  /** Conexões com eventos recebidos antes da subida desta instância. */
  void seed(Collection<UUID> connectionIds, Instant at) {
    connectionIds.forEach(connectionId -> lastProcessed.putIfAbsent(connectionId, at));
    seeded = true;
  }

  /** Conexões com lote gravado dentro da janela; as demais deixam de ser vigiadas. */
  List<UUID> watched(Instant now, Duration window) {
    var limit = now.minus(window);
    var watched = new ArrayList<UUID>();
    lastProcessed.forEach(
        (connectionId, at) -> {
          if (at.isBefore(limit)) {
            lastProcessed.remove(connectionId, at);
            firstSeen.remove(connectionId);
          } else {
            watched.add(connectionId);
          }
        });
    return watched;
  }

  /** Lacunas abertas há pelo menos {@code grace}; as fechadas são esquecidas. */
  List<SequenceGap> due(UUID connectionId, List<SequenceGap> open, Instant now, Duration grace) {
    var seen = firstSeen.computeIfAbsent(connectionId, ignored -> new HashMap<>());
    synchronized (seen) {
      seen.keySet().retainAll(open);
      var due = new ArrayList<SequenceGap>();
      for (var gap : open) {
        var since = seen.computeIfAbsent(gap, ignored -> now);
        if (!since.plus(grace).isAfter(now)) {
          due.add(gap);
        }
      }
      return due;
    }
  }
}
