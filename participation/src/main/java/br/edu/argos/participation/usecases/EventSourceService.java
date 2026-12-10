package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.api.ConnectionHmacKeys;
import br.edu.argos.participation.api.EventSource;
import br.edu.argos.participation.api.EventSourceAuthorization;
import br.edu.argos.participation.api.EventSourceDirectory;
import br.edu.argos.participation.api.EventSourceRejected;
import br.edu.argos.participation.api.EventSourceRejected.Reason;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.HmacKeyDerivation;
import br.edu.argos.participation.domain.OpenConnections;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.api.MonitoringState;
import br.edu.argos.sessions.api.SessionMonitoring;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Contexto e autorização das conexões que enviam eventos, e chaves HMAC das entregas, para o módulo
 * {@code monitoring} (SPEC-015, seção 7.1, P-05): {@code monitoring} não depende de {@code auth},
 * então o dono da conexão é conferido aqui, como no heartbeat.
 */
@Service
class EventSourceService
    implements EventSourceAuthorization, EventSourceDirectory, ConnectionHmacKeys {

  private final ParticipationStore store;
  private final SessionMonitoring sessions;
  private final UserDirectory users;
  private final HmacKeyDerivation hmacKeys;

  EventSourceService(
      ParticipationStore store,
      SessionMonitoring sessions,
      UserDirectory users,
      HmacKeyDerivation hmacKeys) {
    this.store = store;
    this.sessions = sessions;
    this.users = users;
    this.hmacKeys = hmacKeys;
  }

  @Override
  @Transactional(readOnly = true)
  public EventSource authorize(UUID connectionId) {
    var connection = store.findConnection(connectionId).orElseThrow(() -> reject(Reason.NOT_FOUND));
    var participation =
        store.find(connection.participationId()).orElseThrow(() -> reject(Reason.NOT_FOUND));
    var participant = users.findCurrentUser().orElseThrow(() -> reject(Reason.FORBIDDEN));
    if (!participation.participantId().equals(participant.id()) || !wasApproved(participation)) {
      throw reject(Reason.FORBIDDEN);
    }
    if (ConnectionHistory.isReplaced(store, connection)) {
      throw reject(Reason.REPLACED);
    }
    if (awaitsAuthorization(participation, connection)) {
      throw reject(Reason.FORBIDDEN);
    }
    var session =
        sessions
            .findMonitoringState(participation.sessionId())
            .orElseThrow(() -> reject(Reason.NOT_FOUND));
    if (session.startedAt() == null) {
      throw reject(Reason.NOT_STARTED);
    }
    return source(connection, participation, session);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<EventSource> find(UUID connectionId) {
    return store
        .findConnection(connectionId)
        .flatMap(
            connection ->
                store
                    .find(connection.participationId())
                    .flatMap(
                        participation ->
                            sessions
                                .findMonitoringState(participation.sessionId())
                                .map(session -> source(connection, participation, session))));
  }

  @Override
  public String keyFor(UUID connectionId, UUID deliveryId) {
    return Base64.getEncoder().encodeToString(hmacKeys.keyFor(connectionId, deliveryId));
  }

  /**
   * A conexão aguarda a autorização da troca de computador e ainda não é monitorada: o lote é
   * recusado como o de participação não aprovada (RN-22; SPEC-028, seção 7.6, Q-05).
   */
  private boolean awaitsAuthorization(Participation participation, Connection connection) {
    return participation.status() == ParticipationStatus.APPROVED
        && connection.isOpen()
        && OpenConnections.of(participation, store.findOpenConnections(participation.id()))
            .isAwaiting(connection.id());
  }

  /**
   * Aprovada agora, ou encerrada depois de aprovada (fim da sessão ou saída): os eventos ocorridos
   * antes do fim continuam aceitos (CT-095; SPEC-015, Q-01). A recusada também tem {@code
   * verificado_em}, mas fica {@code rejected}; a pendente encerrada pelo fim da sessão não tem.
   */
  private static boolean wasApproved(Participation participation) {
    return participation.status() == ParticipationStatus.APPROVED
        || (participation.status() == ParticipationStatus.ENDED
            && participation.verifiedAt() != null);
  }

  private static EventSource source(
      Connection connection, Participation participation, MonitoringState session) {
    return new EventSource(
        connection.id(),
        participation.id(),
        participation.sessionId(),
        session.startedAt(),
        connection.endedAt());
  }

  private static EventSourceRejected reject(Reason reason) {
    return new EventSourceRejected(reason);
  }
}
