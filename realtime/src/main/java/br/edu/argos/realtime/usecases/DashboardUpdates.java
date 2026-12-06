package br.edu.argos.realtime.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.realtime.usecases.DashboardUpdate.EventUpdate;
import br.edu.argos.realtime.usecases.DashboardUpdate.ParticipantChange;
import br.edu.argos.realtime.usecases.DashboardUpdate.ParticipantUpdate;
import br.edu.argos.realtime.usecases.DashboardUpdate.ParticipationStatus;
import br.edu.argos.realtime.usecases.DashboardUpdate.SessionChange;
import br.edu.argos.realtime.usecases.DashboardUpdate.SessionStatus;
import br.edu.argos.realtime.usecases.DashboardUpdate.SessionUpdate;
import br.edu.argos.sessions.api.SessionMonitoring;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Monta as atualizações do stream depois do commit (SPEC-018, seções 7.3 e 7.4): o participante com
 * a matrícula e o nome, o estado e o horário-limite da sessão e o {@link EventView} completo. Vazio
 * quando o dado sumiu.
 */
@Component
public class DashboardUpdates {

  private final UserDirectory users;
  private final SessionMonitoring sessions;
  private final EventViews events;

  DashboardUpdates(UserDirectory users, SessionMonitoring sessions, EventViews events) {
    this.users = users;
    this.sessions = sessions;
    this.events = events;
  }

  public Optional<DashboardUpdate> participant(
      ParticipantChange kind,
      ParticipationStatus status,
      UUID participationId,
      UUID connectionId,
      UUID participantId,
      Instant occurredAt) {
    return Optional.ofNullable(users.findProfilesByIds(Set.of(participantId)).get(participantId))
        .map(
            profile ->
                new ParticipantUpdate(
                    kind,
                    participationId,
                    connectionId,
                    participantId,
                    profile.registration(),
                    profile.name(),
                    status,
                    occurredAt));
  }

  public Optional<DashboardUpdate> session(SessionChange kind, UUID sessionId, Instant occurredAt) {
    return sessions
        .findMonitoringState(sessionId)
        .map(
            state ->
                new SessionUpdate(
                    kind,
                    sessionId,
                    switch (state.state()) {
                      case CREATED -> SessionStatus.CREATED;
                      case IN_PROGRESS -> SessionStatus.IN_PROGRESS;
                      case FINISHED -> SessionStatus.FINISHED;
                    },
                    state.deadline(),
                    occurredAt));
  }

  public Optional<DashboardUpdate> event(UUID eventId) {
    return events.find(eventId).map(located -> new EventUpdate(located.event()));
  }
}
