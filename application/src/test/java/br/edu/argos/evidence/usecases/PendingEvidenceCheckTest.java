package br.edu.argos.evidence.usecases;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.argos.evidence.ports.EvidenceFiles;
import br.edu.argos.evidence.ports.EvidenceFiles.Unconfirmed;
import br.edu.argos.evidence.ports.EvidenceStore;
import br.edu.argos.evidence.ports.EvidenceStore.PendingCheck;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PendingEvidenceCheckTest {

  private static final Instant NOW = Instant.parse("2026-12-08T18:30:00Z");
  private final EvidenceStore store = mock(EvidenceStore.class);
  private final EvidenceFiles files = mock(EvidenceFiles.class);
  private final ReconcileEvidence reconcile = mock(ReconcileEvidence.class);
  private final Clock clock = mock(Clock.class);

  @Test
  void advancesBeyondAnOlderUnavailableObjectBeforeItRetries() {
    var older = new PendingCheck(UUID.randomUUID(), "older", NOW.minusSeconds(1000));
    var newer = new PendingCheck(UUID.randomUUID(), "newer", NOW.minusSeconds(900));
    var nextRun = NOW.plusSeconds(30);
    when(clock.instant()).thenReturn(NOW);
    when(store.dueChecks(NOW, null, 1)).thenReturn(List.of(older));
    when(store.dueChecks(nextRun, older, 1)).thenReturn(List.of(newer));
    when(files.inspect(older.storageKey())).thenReturn(Unconfirmed.UNAVAILABLE);
    when(files.inspect(newer.storageKey())).thenReturn(Unconfirmed.ABSENT);
    when(reconcile.onInspection(newer, Unconfirmed.ABSENT, nextRun))
        .thenReturn(ReconcileEvidence.CheckResult.NOT_RECEIVED);

    var job =
        new PendingEvidenceCheck(
            store, files, reconcile, clock, true, 1, Duration.ofMinutes(1), Duration.ofSeconds(20));
    job.check();
    when(clock.instant()).thenReturn(nextRun);
    job.check();

    verify(files).inspect(older.storageKey());
    verify(files).inspect(newer.storageKey());
    verify(reconcile).onInspection(newer, Unconfirmed.ABSENT, nextRun);
  }

  @Test
  void doesNotStartStorageWorkIfSelectionAlreadyUsedTheExecutionBudget() {
    var candidate = new PendingCheck(UUID.randomUUID(), "fixture", NOW.minusSeconds(1000));
    when(clock.instant()).thenReturn(NOW);
    when(store.dueChecks(NOW, null, 1))
        .thenAnswer(
            call -> {
              Thread.sleep(40);
              return List.of(candidate);
            });

    new PendingEvidenceCheck(
            store, files, reconcile, clock, true, 1, Duration.ofMinutes(1), Duration.ofMillis(10))
        .check();

    verify(files, never()).inspect(anyString());
  }
}
