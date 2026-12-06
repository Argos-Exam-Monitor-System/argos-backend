package br.edu.argos.monitoring.usecases;

import br.edu.argos.monitoring.ports.ClientEventStore;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Conferência adiada das lacunas de sequência (RNF-21; SPEC-015, seção 7.9, P-04): uma sequência
 * que falta abaixo da maior recebida vira {@code event_chain_broken} ({@code sequence_gap}) quando
 * a lacuna fica aberta por {@code argos.monitoring.gap-grace} (padrão de 60 s), uma vez por lacuna.
 * Só as conexões com lote gravado em {@code argos.monitoring.gap-watch-window} (padrão de 15 min)
 * são vigiadas.
 */
@Service
public class DetectSequenceGapsUseCase {

  private final ClientEventStore store;
  private final SequenceGapWatch watch;
  private final SequenceGapReporter reporter;
  private final Duration grace;
  private final Duration watchWindow;

  DetectSequenceGapsUseCase(
      ClientEventStore store,
      SequenceGapWatch watch,
      SequenceGapReporter reporter,
      @Value("${argos.monitoring.gap-grace:PT60S}") Duration grace,
      @Value("${argos.monitoring.gap-watch-window:PT15M}") Duration watchWindow) {
    this.store = store;
    this.watch = watch;
    this.reporter = reporter;
    this.grace = grace;
    this.watchWindow = watchWindow;
  }

  public void execute(Instant now) {
    if (watch.needsSeed()) {
      watch.seed(store.findConnectionsReceivingSince(now.minus(watchWindow)), now);
    }
    for (var connectionId : watch.watched(now, watchWindow)) {
      var due = watch.due(connectionId, store.findGaps(connectionId), now, grace);
      if (!due.isEmpty()) {
        reporter.report(connectionId, due, now);
      }
    }
  }
}
