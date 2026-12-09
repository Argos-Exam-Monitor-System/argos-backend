package br.edu.argos.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    name = "argos.retention.enabled",
    havingValue = "true",
    matchIfMissing = true)
final class RetentionSweep {

  private static final Logger LOG = LoggerFactory.getLogger(RetentionSweep.class);
  private static final Duration RETENTION = Duration.ofDays(180);
  private final RetentionStore store;
  private final Clock clock;
  private final LocalTime schedule;
  private final ZoneId zone;
  private final int batchSize;
  private final int maxBatches;
  private final Duration budget;

  private Instant completedWindow;

  RetentionSweep(
      RetentionStore store,
      @Qualifier("scheduledJobsClock") Clock clock,
      @Value("${argos.retention.schedule:03:00}") String schedule,
      @Value("${argos.retention.zone:America/Fortaleza}") String zone,
      @Value("${argos.retention.batch-size:500}") int batchSize,
      @Value("${argos.retention.max-batches:10}") int maxBatches,
      @Value("${argos.retention.run-budget:PT60S}") Duration budget) {
    if (batchSize < 1 || maxBatches < 1 || budget.isNegative() || budget.isZero()) {
      throw new IllegalArgumentException("Limites inválidos para o expurgo.");
    }
    this.store = store;
    this.clock = clock;
    this.schedule = LocalTime.parse(schedule);
    this.zone = ZoneId.of(zone);
    this.batchSize = batchSize;
    this.maxBatches = maxBatches;
    this.budget = budget;
  }

  @Scheduled(scheduler = "t29Scheduler", fixedDelay = 60_000, initialDelay = 60_000)
  void checkWindow() {
    var now = clock.instant().atZone(zone);
    var window = now.toLocalDate().atTime(schedule).atZone(zone);
    if (now.isBefore(window)) {
      window = window.minusDays(1);
    }
    Instant cycle = window.toInstant();
    if (completedWindow != null && !cycle.isAfter(completedWindow)) {
      return;
    }
    var cutoff = cycle.minus(RETENTION);
    long started = System.nanoTime();
    var events = 0;
    var evidence = 0;
    var reports = 0;
    var reservations = 0;
    var batches = 0;
    var result = "limit";
    try {
      while (batches < maxBatches && System.nanoTime() - started < budget.toNanos()) {
        var batch = store.deleteBatch(cutoff, batchSize);
        if (!batch.ran()) {
          result = "busy";
          break;
        }
        batches++;
        events += batch.events();
        evidence += batch.evidence();
        reports += batch.reports();
        reservations += batch.reservations();
        if (batch.deferred() > 0) {
          result = "busy";
          break;
        }
        if (batch.rootCount() < batchSize) {
          completedWindow = cycle;
          result = "complete";
          break;
        }
      }
      if ("limit".equals(result)) {
        completedWindow = cycle;
      }
      if (completedWindow != null && completedWindow.equals(cycle)) {
        LOG.atInfo()
            .addKeyValue("routine", "retention")
            .addKeyValue("sample_size_limit", batchSize)
            .addKeyValue("protected_records_sample", store.sampleProtections(cutoff, batchSize))
            .log("Registros antigos preservados na amostra do expurgo.");
      }
    } catch (RuntimeException failure) {
      result = "failed";
      LOG.atWarn()
          .addKeyValue("error", failure.getClass().getSimpleName())
          .log("Falha no expurgo de registros.");
    } finally {
      LOG.atInfo()
          .addKeyValue("routine", "retention")
          .addKeyValue("cutoff", cutoff)
          .addKeyValue("result", result)
          .addKeyValue("batches", batches)
          .addKeyValue("events", events)
          .addKeyValue("evidence", evidence)
          .addKeyValue("reports", reports)
          .addKeyValue("reservations", reservations)
          .addKeyValue("duration_ms", Duration.ofNanos(System.nanoTime() - started).toMillis())
          .log("Execução do expurgo concluída.");
    }
  }
}
