package br.edu.argos.monitoring.usecases;

import br.edu.argos.monitoring.domain.SequenceGap;
import br.edu.argos.monitoring.domain.ServerEvent;
import br.edu.argos.monitoring.ports.ClientEventStore;
import br.edu.argos.monitoring.ports.ServerEventStore;
import br.edu.argos.participation.api.EventSourceDirectory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grava o {@code event_chain_broken} de cada lacuna vencida, com a conexão travada como no consumo
 * (Q-04): a lacuna precisa continuar aberta e não pode cruzar uma já sinalizada, o que evita a
 * repetição entre instâncias e quando uma parte da lacuna chega depois (P-04).
 */
@Component
class SequenceGapReporter {

  private static final Logger LOG = LoggerFactory.getLogger(SequenceGapReporter.class);

  private final EventSourceDirectory sources;
  private final ClientEventStore store;
  private final ServerEventStore serverEvents;
  private final ApplicationEventPublisher events;

  SequenceGapReporter(
      EventSourceDirectory sources,
      ClientEventStore store,
      ServerEventStore serverEvents,
      ApplicationEventPublisher events) {
    this.sources = sources;
    this.store = store;
    this.serverEvents = serverEvents;
    this.events = events;
  }

  @Transactional
  public void report(UUID connectionId, List<SequenceGap> due, Instant now) {
    var source = sources.find(connectionId);
    if (source.isEmpty()) {
      return;
    }
    store.lockConnection(connectionId);
    var reported = new ArrayList<>(store.findReportedGaps(connectionId));
    var open = new HashSet<>(store.findGaps(connectionId));
    for (var gap : due) {
      if (!open.contains(gap) || reported.stream().anyMatch(gap::overlaps)) {
        continue;
      }
      LOG.warn("Lacuna de sequência {} a {} na conexão {}.", gap.from(), gap.to(), connectionId);
      var event = ServerEvent.sequenceGap(connectionId, gap.from(), gap.to(), now);
      serverEvents.save(event);
      events.publishEvent(
          MonitoringAlerts.of(event, source.get().sessionId(), source.get().participationId()));
      reported.add(gap);
    }
  }
}
