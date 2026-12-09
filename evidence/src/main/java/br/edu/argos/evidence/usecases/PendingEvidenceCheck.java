package br.edu.argos.evidence.usecases;

import br.edu.argos.evidence.ports.EvidenceFiles;
import br.edu.argos.evidence.ports.EvidenceFiles.Found;
import br.edu.argos.evidence.ports.EvidenceFiles.Unconfirmed;
import br.edu.argos.evidence.ports.EvidenceStore;
import br.edu.argos.evidence.ports.EvidenceStore.PendingCheck;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Seleciona trabalho pelo fim persistido da sessão para recuperar janelas perdidas. */
@Component
final class PendingEvidenceCheck {

  private static final Logger LOG = LoggerFactory.getLogger(PendingEvidenceCheck.class);
  private final EvidenceStore store;
  private final EvidenceFiles files;
  private final ReconcileEvidence reconcile;
  private final Clock clock;
  private final boolean enabled;
  private final int batchSize;
  private final Duration retryDelay;
  private final Duration budget;

  // Só controla a cadência nesta instância. O banco é a fonte das pendências após reinício.
  private final Map<UUID, Instant> retryAt = new HashMap<>();
  private PendingCheck cursor;

  PendingEvidenceCheck(
      EvidenceStore store,
      EvidenceFiles files,
      ReconcileEvidence reconcile,
      @Qualifier("scheduledJobsClock") Clock clock,
      @Value("${argos.evidence.pending-check.enabled:true}") boolean enabled,
      @Value("${argos.evidence.pending-check.batch-size:50}") int batchSize,
      @Value("${argos.evidence.pending-check.retry-delay:PT60S}") Duration retryDelay,
      @Value("${argos.evidence.pending-check.run-budget:PT20S}") Duration budget) {
    if (batchSize < 1
        || retryDelay.isNegative()
        || retryDelay.isZero()
        || budget.isNegative()
        || budget.isZero()) {
      throw new IllegalArgumentException("Limites inválidos para a conferência de evidências.");
    }
    this.store = store;
    this.files = files;
    this.reconcile = reconcile;
    this.clock = clock;
    this.enabled = enabled;
    this.batchSize = batchSize;
    this.retryDelay = retryDelay;
    this.budget = budget;
  }

  @Scheduled(
      scheduler = "t29Scheduler",
      fixedDelayString = "${argos.evidence.pending-check.interval:PT30S}",
      initialDelayString = "${argos.evidence.pending-check.interval:PT30S}")
  void check() {
    if (!enabled) {
      return;
    }
    long started = System.nanoTime();
    var now = clock.instant();
    var results = new java.util.TreeMap<String, Integer>();
    retryAt.values().removeIf(next -> !next.isAfter(now));
    try {
      var batch = store.dueChecks(now, cursor, batchSize);
      int examined = 0;
      for (var candidate : batch) {
        if (System.nanoTime() - started >= budget.toNanos()) {
          break;
        }
        cursor = candidate;
        examined++;
        if (retryAt.containsKey(candidate.id())) {
          results.merge("RETRY_PENDING", 1, Integer::sum);
          continue;
        }
        var result = checkOne(candidate);
        results.merge(result, 1, Integer::sum);
        if ("UNAVAILABLE".equals(result)) {
          break;
        }
      }
      if (examined == batch.size() && batch.size() < batchSize) {
        cursor = null;
      }
    } catch (RuntimeException failure) {
      results.merge("QUERY_FAILED", 1, Integer::sum);
      LOG.atWarn()
          .addKeyValue("error", failure.getClass().getSimpleName())
          .log("Falha ao selecionar evidências para conferência.");
    }
    if (!results.isEmpty()) {
      LOG.atInfo()
          .addKeyValue("routine", "evidence_pending_check")
          .addKeyValue("results", results)
          .addKeyValue("duration_ms", Duration.ofNanos(System.nanoTime() - started).toMillis())
          .log("Conferência de evidências concluída.");
    }
  }

  private String checkOne(PendingCheck candidate) {
    try {
      var observedAt = clock.instant();
      var inspection = files.inspect(candidate.storageKey());
      if (inspection instanceof Found || inspection == Unconfirmed.ABSENT) {
        var outcome = reconcile.onInspection(candidate, inspection, observedAt);
        switch (outcome) {
          case INCONCLUSIVE, OUTSIDE_WINDOW ->
              retryAt.put(candidate.id(), clock.instant().plus(retryDelay));
          default -> {}
        }
        return outcome.name();
      }
      retryAt.put(candidate.id(), clock.instant().plus(retryDelay));
      return ((Unconfirmed) inspection).name();
    } catch (RuntimeException failure) {
      retryAt.put(candidate.id(), clock.instant().plus(retryDelay));
      LOG.atWarn()
          .addKeyValue("error", failure.getClass().getSimpleName())
          .log("Falha ao conferir evidência.");
      return "CHECK_FAILED";
    }
  }
}
