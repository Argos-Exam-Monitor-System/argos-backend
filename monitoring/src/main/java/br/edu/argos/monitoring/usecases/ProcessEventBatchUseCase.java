package br.edu.argos.monitoring.usecases;

import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.EventBatch;
import br.edu.argos.monitoring.domain.EventClassification;
import br.edu.argos.monitoring.domain.OccurrenceWindow;
import br.edu.argos.monitoring.domain.ServerEvent;
import br.edu.argos.monitoring.domain.exceptions.UnknownConnectionException;
import br.edu.argos.monitoring.domain.integrity.ChainVerification;
import br.edu.argos.monitoring.domain.integrity.KeyPeriods;
import br.edu.argos.monitoring.ports.ClientEventStore;
import br.edu.argos.monitoring.ports.ServerEventStore;
import br.edu.argos.participation.api.ConnectionHmacKeys;
import br.edu.argos.participation.api.EventSource;
import br.edu.argos.participation.api.EventSourceDirectory;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumo de um lote de {@code api.eventos.processar} (SPEC-015, seções 7.5 a 7.12), numa transação
 * só: o ack sai depois do commit. Grava cada evento uma vez (B8; RNF-07), reaplica a blacklist da
 * versão do evento (RF-39), confere a cadeia de HMAC (RNF-21), registra os eventos do servidor dos
 * indícios de manipulação (PT-PD-01, RN-17) e publica {@code AlertaGerado} e {@code
 * PrintRegistrado}. Nenhum evento é convertido em fraude (RN-08).
 */
@Service
public class ProcessEventBatchUseCase {

  private static final Logger LOG = LoggerFactory.getLogger(ProcessEventBatchUseCase.class);

  private final EventSourceDirectory sources;
  private final ConnectionHmacKeys keys;
  private final ClientEventStore store;
  private final ServerEventStore serverEvents;
  private final BlacklistVersions blacklists;
  private final SequenceGapWatch gapWatch;
  private final ApplicationEventPublisher events;
  private final Duration clockTolerance;

  ProcessEventBatchUseCase(
      EventSourceDirectory sources,
      ConnectionHmacKeys keys,
      ClientEventStore store,
      ServerEventStore serverEvents,
      BlacklistVersions blacklists,
      SequenceGapWatch gapWatch,
      ApplicationEventPublisher events,
      @Value("${argos.monitoring.clock-tolerance:PT5S}") Duration clockTolerance) {
    this.sources = sources;
    this.keys = keys;
    this.store = store;
    this.serverEvents = serverEvents;
    this.blacklists = blacklists;
    this.gapWatch = gapWatch;
    this.events = events;
    this.clockTolerance = clockTolerance;
  }

  /**
   * Processa o lote.
   *
   * @throws UnknownConnectionException se a conexão não existir (falha comum: três tentativas)
   */
  @Transactional
  public void process(EventBatch batch) {
    var connectionId = batch.connectionId();
    var source = sources.find(connectionId).orElseThrow(UnknownConnectionException::new);
    store.lockConnection(connectionId);
    var now = MonitoringClock.now();
    var window = window(source, batch.receivedAt());

    var stored = new ArrayList<ClientEvent>();
    var detected = new ArrayList<ServerEvent>();
    var ordered =
        batch.events().stream().sorted(Comparator.comparingLong(ClientEvent::sequence)).toList();
    for (var event : ordered) {
      if (!event.connectionId().equals(connectionId)
          || window.isEmpty()
          || !window.get().contains(event.occurredAt())) {
        // A sessão pode ter terminado entre a rota e o consumo (RNF-24; seção 7.3).
        LOG.warn(
            "Evento de sequência {} da conexão {} descartado: fora do período da sessão.",
            event.sequence(),
            connectionId);
        continue;
      }
      var server =
          blacklists
              .forEvent(source.sessionId(), event.blacklistVersion())
              .classify(event.type(), event.data());
      var divergence = server.classification() != event.classification();
      if (store.insert(event, batch.receivedAt(), divergence)) {
        stored.add(event);
        if (event.classification() == EventClassification.ALERT || divergence) {
          events.publishEvent(
              MonitoringAlerts.of(
                  event,
                  source.sessionId(),
                  source.participationId(),
                  divergence,
                  server.itemName(),
                  batch.receivedAt()));
        } else {
          events.publishEvent(
              MonitoringAlerts.record(
                  event, source.sessionId(), source.participationId(), batch.receivedAt()));
        }
        if (event.hasPrint()) {
          events.publishEvent(
              MonitoringAlerts.print(event, source.sessionId(), source.participationId()));
        }
      } else {
        reusedSequence(event, now).ifPresent(detected::add);
      }
    }
    detected.addAll(unsignedRuns(stored, batch.receivedAt()));
    detected.addAll(verifyChain(connectionId, stored, now));
    for (var serverEvent : detected) {
      serverEvents.save(serverEvent);
      events.publishEvent(
          MonitoringAlerts.of(serverEvent, source.sessionId(), source.participationId()));
    }
    gapWatch.processed(connectionId, now);
  }

  private Optional<OccurrenceWindow> window(EventSource source, Instant receivedAt) {
    if (source.sessionStartedAt() == null) {
      return Optional.empty();
    }
    return Optional.of(
        OccurrenceWindow.of(
            source.sessionStartedAt(), source.connectionEndedAt(), receivedAt, clockTolerance));
  }

  /**
   * Linha não inserida: mesmo {@code id} é retransmissão e é ignorada em silêncio (MQ-002, MQ-004,
   * DER-007); mesma sequência com outro {@code id} é reuso, que vira {@code event_chain_broken} uma
   * vez por evento recusado (DER-006; Q-05).
   */
  private Optional<ServerEvent> reusedSequence(ClientEvent event, Instant now) {
    var connectionId = event.connectionId();
    var storedId = store.findIdBySequence(connectionId, event.sequence());
    if (storedId.isEmpty()
        || storedId.get().equals(event.id())
        || store.exists(event.id())
        || store.hasReuseAlert(connectionId, event.id())) {
      return Optional.empty();
    }
    return Optional.of(
        ServerEvent.sequenceReused(
            connectionId, event.sequence(), storedId.get(), event.id(), now));
  }

  /**
   * Um {@code client_restarted_offline} por trecho contínuo de eventos sem HMAC gravados neste lote
   * (PT-PD-06; Q-07).
   */
  private static List<ServerEvent> unsignedRuns(List<ClientEvent> stored, Instant receivedAt) {
    var runs = new ArrayList<ServerEvent>();
    ClientEvent first = null;
    ClientEvent last = null;
    for (var event : stored) {
      if (event.signed()) {
        continue;
      }
      if (last != null && event.sequence() == last.sequence() + 1) {
        last = event;
        continue;
      }
      if (first != null) {
        runs.add(restarted(first, last, receivedAt));
      }
      first = event;
      last = event;
    }
    if (first != null) {
      runs.add(restarted(first, last, receivedAt));
    }
    return runs;
  }

  private static ServerEvent restarted(ClientEvent first, ClientEvent last, Instant receivedAt) {
    return ServerEvent.clientRestartedOffline(
        first.connectionId(),
        last.sequence() - first.sequence() + 1,
        first.sequence(),
        last.sequence(),
        first.occurredAt(),
        receivedAt);
  }

  /**
   * Confere os eventos gravados agora e o seguinte de cada um, se já tinha chegado e depende dele
   * (Q-06): cada par (anterior, evento) é conferido uma vez, quando o segundo dos dois é gravado. A
   * mensagem é remontada das linhas gravadas.
   */
  private List<ServerEvent> verifyChain(UUID connectionId, List<ClientEvent> stored, Instant now) {
    if (stored.isEmpty()) {
      return List.of();
    }
    var periods = new KeyPeriods(store.findKeyDeliveries(connectionId));
    var newlyStored = new HashSet<Long>();
    var candidates = new TreeSet<Long>();
    for (var event : stored) {
      newlyStored.add(event.sequence());
      candidates.add(event.sequence());
      candidates.add(event.sequence() + 1);
    }
    var needed = new TreeSet<>(candidates);
    candidates.forEach(sequence -> needed.add(sequence - 1));
    needed.remove(0L);
    var rows = store.findBySequences(connectionId, needed);

    var problems = new ArrayList<ServerEvent>();
    for (var sequence : candidates) {
      var event = rows.get(sequence);
      if (event == null
          || (!newlyStored.contains(sequence) && ChainVerification.startsPeriod(event, periods))) {
        // Ausente, ou já conferido quando foi gravado, por abrir o período da chave.
        continue;
      }
      var outcome =
          ChainVerification.verify(
              event, Optional.ofNullable(rows.get(sequence - 1)), periods, keys::keyFor);
      if (outcome == ChainVerification.Outcome.INVALID) {
        LOG.warn(
            "HMAC do evento de sequência {} da conexão {} não confere.", sequence, connectionId);
        problems.add(ServerEvent.invalidHmac(connectionId, sequence, event.id(), now));
      }
    }
    return problems;
  }
}
