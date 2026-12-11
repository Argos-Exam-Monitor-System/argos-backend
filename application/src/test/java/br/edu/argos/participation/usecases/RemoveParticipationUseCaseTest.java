package br.edu.argos.participation.usecases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.participation.api.ParticipanteRetirado;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.EnvironmentReport;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.domain.exceptions.ParticipationConflictException;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.api.SessionDirectory;
import br.edu.argos.sessions.api.SessionView;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

class RemoveParticipationUseCaseTest {
  private final Instant now = Instant.parse("2026-12-11T12:00:00Z");
  private final UUID teacher = UUID.randomUUID();
  private final Participation pending =
      Participation.request(UUID.randomUUID(), UUID.randomUUID(), now, true, now);
  private final ParticipationStore store = mock(ParticipationStore.class);
  private final SessionDirectory sessions = mock(SessionDirectory.class);
  private final UserDirectory users = mock(UserDirectory.class);
  private final ParticipationDetailsLoader details = mock(ParticipationDetailsLoader.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
  private final RemoveParticipationUseCase useCase =
      new RemoveParticipationUseCase(
          users, new ParticipationTransitions(store, sessions), details, events);

  private void prepare(Participation participation, boolean finished) {
    var session = mock(SessionView.class);
    when(session.isFinished()).thenReturn(finished);
    when(sessions.findSession(participation.sessionId())).thenReturn(Optional.of(session));
    when(store.findForUpdate(participation.id())).thenReturn(Optional.of(participation));
    when(users.registerCurrentUser())
        .thenReturn(Optional.of(new UserSummary(teacher, "Professor")));
  }

  @Test
  void closesActiveAndAwaitingConnectionsAndIdentifiesTheTeacher() {
    var approved = pending.approve(teacher, now);
    prepare(approved, false);
    var report = new EnvironmentReport("Windows sintético", "90000004", "{}");
    var active = Connection.open(approved.id(), UUID.randomUUID(), report, false, now);
    var awaiting =
        Connection.open(approved.id(), UUID.randomUUID(), report, false, now.plusSeconds(1));
    when(store.findOpenConnections(approved.id())).thenReturn(List.of(active, awaiting));

    useCase.execute(approved.id());

    var saved = ArgumentCaptor.forClass(Participation.class);
    verify(store).save(saved.capture());
    assertThat(saved.getValue().status()).isEqualTo(ParticipationStatus.ENDED);
    assertThat(saved.getValue().endedAt()).isNotNull();
    var connections = ArgumentCaptor.forClass(Connection.class);
    verify(store, org.mockito.Mockito.times(2)).saveConnection(connections.capture());
    assertThat(connections.getAllValues()).allMatch(connection -> !connection.isOpen());
    var event = ArgumentCaptor.forClass(ParticipanteRetirado.class);
    verify(events).publishEvent(event.capture());
    assertThat(event.getValue().removedBy()).isEqualTo(teacher);
    assertThat(event.getValue().participantId()).isEqualTo(approved.participantId());
    assertThat(event.getValue().connectionId()).isEqualTo(active.id());
    assertThat(event.getValue().eventId()).isNotNull();
    assertThat(saved.getValue().requestAgain(now.plusSeconds(10), true).status())
        .isEqualTo(ParticipationStatus.PENDING);
  }

  @Test
  void rejectsEveryNonApprovedStateWithoutSavingOrPublishing() {
    var approved = pending.approve(teacher, now);
    for (var previous : List.of(pending, pending.reject(teacher, now), approved.remove(now))) {
      prepare(previous, false);
      assertThatThrownBy(() -> useCase.execute(previous.id()))
          .isInstanceOf(ParticipationConflictException.class);
    }
    verify(store, never()).save(any());
    verify(store, never()).saveConnection(any());
    verify(events, never()).publishEvent(any(Object.class));
  }

  @Test
  void rejectsFinishedSessionWithoutChangingTheApprovedParticipation() {
    prepare(pending.approve(teacher, now), true);
    assertThatThrownBy(() -> useCase.execute(pending.id()))
        .isInstanceOf(ParticipationConflictException.class);
    verify(store, never()).save(any());
    verify(events, never()).publishEvent(any(Object.class));
  }
}
