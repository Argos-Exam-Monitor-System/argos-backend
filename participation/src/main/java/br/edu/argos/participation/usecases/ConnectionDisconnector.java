package br.edu.argos.participation.usecases;

import br.edu.argos.participation.api.ParticipanteDesconectado;
import br.edu.argos.participation.domain.OpenConnections;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.domain.Presence;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.api.SessionMonitoring;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Desconecta uma conexão na própria transação, com bloqueio da linha e nova conferência, porque o
 * heartbeat pode ter chegado depois da leitura da detecção (SPEC-014, seção 7.6, Q-06).
 */
@Component
class ConnectionDisconnector {

  private final ParticipationStore store;
  private final SessionMonitoring sessions;
  private final ApplicationEventPublisher events;

  ConnectionDisconnector(
      ParticipationStore store, SessionMonitoring sessions, ApplicationEventPublisher events) {
    this.store = store;
    this.sessions = sessions;
    this.events = events;
  }

  /** {@code true} quando esta chamada desconectou a conexão. */
  @Transactional
  public boolean disconnect(UUID connectionId, Instant now) {
    var connection = store.findConnectionForUpdate(connectionId).orElse(null);
    if (connection == null || !connection.isOnline()) {
      return false;
    }
    var participation = store.find(connection.participationId()).orElse(null);
    if (participation == null || participation.status() != ParticipationStatus.APPROVED) {
      return false;
    }
    // A conexão que aguarda a troca de computador não é monitorada (SPEC-028, Q-05).
    if (OpenConnections.of(participation, store.findOpenConnections(participation.id()))
        .isAwaiting(connection.id())) {
      return false;
    }
    var session = sessions.findMonitoringState(participation.sessionId()).orElse(null);
    if (session == null || !session.isInProgress()) {
      return false;
    }
    var reference =
        Presence.reference(
            connection.lastSignalAt(), session.startedAt(), participation.verifiedAt());
    if (!Presence.isLost(reference, now)) {
      return false;
    }
    store.saveConnection(connection.disconnect());
    events.publishEvent(
        new ParticipanteDesconectado(
            participation.id(),
            participation.sessionId(),
            participation.participantId(),
            connection.id(),
            connection.lastSignalAt(),
            Presence.disconnectedAt(reference)));
    return true;
  }
}
