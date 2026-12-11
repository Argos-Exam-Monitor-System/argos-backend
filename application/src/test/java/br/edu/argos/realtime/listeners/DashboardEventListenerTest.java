package br.edu.argos.realtime.listeners;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.argos.monitoring.api.AlertaAnalisado;
import br.edu.argos.participation.api.ParticipanteRetirado;
import br.edu.argos.participation.api.TrocaDeComputadorAutorizada;
import br.edu.argos.participation.api.TrocaDeComputadorSolicitada;
import br.edu.argos.realtime.ports.DashboardPublisher;
import br.edu.argos.realtime.usecases.DashboardUpdate;
import br.edu.argos.realtime.usecases.DashboardUpdate.ParticipantChange;
import br.edu.argos.realtime.usecases.DashboardUpdate.ParticipationStatus;
import br.edu.argos.realtime.usecases.DashboardUpdates;
import br.edu.argos.realtime.usecases.SessionLanes;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Entrega depois do commit (SPEC-018, Q-05): nada vai ao stream antes do commit nem depois de
 * rollback, e sem inscritos a atualização nem é montada.
 */
class DashboardEventListenerTest {

  private final UUID session = UUID.randomUUID();
  private final AlertaAnalisado reviewed =
      new AlertaAnalisado(
          UUID.randomUUID(),
          session,
          UUID.randomUUID(),
          UUID.randomUUID(),
          UUID.randomUUID(),
          Instant.parse("2026-12-03T13:10:00Z"));

  private DashboardUpdates updates;
  private DashboardPublisher publisher;
  private DashboardUpdate update;
  private DashboardEventListener listener;

  @BeforeEach
  void setUp() {
    updates = mock(DashboardUpdates.class);
    publisher = mock(DashboardPublisher.class);
    update =
        new DashboardUpdate.SessionUpdate(
            DashboardUpdate.SessionChange.ENDED,
            session,
            DashboardUpdate.SessionStatus.FINISHED,
            Instant.parse("2026-12-03T15:00:00Z"),
            Instant.parse("2026-12-03T13:10:00Z"));
    var lanes = mock(SessionLanes.class);
    doAnswer(
            invocation -> {
              invocation.<Runnable>getArgument(1).run();
              return null;
            })
        .when(lanes)
        .submit(any(), any());
    when(updates.event(reviewed.eventId())).thenReturn(Optional.of(update));
    when(publisher.hasSubscribers(session)).thenReturn(true);
    listener = new DashboardEventListener(updates, publisher, lanes);
  }

  @AfterEach
  void clearSynchronization() {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.clearSynchronization();
    }
  }

  @Test
  void publishesOnlyAfterTheCommit() {
    TransactionSynchronizationManager.initSynchronization();

    listener.on(reviewed);
    verify(publisher, never()).publish(any(), any());

    TransactionSynchronizationManager.getSynchronizations()
        .forEach(TransactionSynchronization::afterCommit);
    verify(publisher).publish(session, update);
  }

  @Test
  void publishesNothingAfterARollback() {
    TransactionSynchronizationManager.initSynchronization();

    listener.on(reviewed);
    TransactionSynchronizationManager.getSynchronizations()
        .forEach(
            synchronization ->
                synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

    verify(publisher, never()).publish(any(), any());
    verify(updates, never()).event(any());
  }

  @Test
  void withoutSubscribersBuildsNothing() {
    when(publisher.hasSubscribers(session)).thenReturn(false);

    listener.on(reviewed);

    verify(updates, never()).event(any());
    verify(publisher, never()).publish(any(), any());
  }

  @Test
  void outsideATransactionPublishesAtOnce() {
    listener.on(reviewed);

    verify(publisher).publish(session, update);
  }

  @Test
  void removalPublishesEndedParticipationWithItsOwnKind() {
    var event =
        new ParticipanteRetirado(
            UUID.randomUUID(),
            session,
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            Instant.parse("2026-12-11T12:00:00Z"),
            UUID.randomUUID());
    listener.on(event);
    verify(updates)
        .participant(
            ParticipantChange.REMOVED,
            ParticipationStatus.ENDED,
            event.participationId(),
            event.connectionId(),
            event.participantId(),
            event.removedAt());
  }

  /** Troca pedida (T54): {@code requested} com a participação aprovada e a conexão que aguarda. */
  @Test
  void computerSwitchRequestedIsARequestOfTheApprovedParticipation() {
    var event =
        new TrocaDeComputadorSolicitada(
            UUID.randomUUID(),
            session,
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            Instant.parse("2026-12-03T13:20:00Z"));

    listener.on(event);

    verify(updates)
        .participant(
            eq(ParticipantChange.REQUESTED),
            eq(ParticipationStatus.APPROVED),
            eq(event.participationId()),
            eq(event.connectionId()),
            eq(event.participantId()),
            eq(event.requestedAt()));
  }

  /** Troca autorizada (T54): {@code connected} na conexão nova, com a participação aprovada. */
  @Test
  void computerSwitchAuthorizedConnectsTheNewConnection() {
    var event =
        new TrocaDeComputadorAutorizada(
            UUID.randomUUID(),
            session,
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            Instant.parse("2026-12-03T13:25:00Z"));

    listener.on(event);

    verify(updates)
        .participant(
            eq(ParticipantChange.CONNECTED),
            eq(ParticipationStatus.APPROVED),
            eq(event.participationId()),
            eq(event.connectionId()),
            eq(event.participantId()),
            eq(event.authorizedAt()));
  }
}
