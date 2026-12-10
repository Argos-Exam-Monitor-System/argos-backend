package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.OpenConnections;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.domain.Presence;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.api.SessionMonitoring;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Detecção de 15 s sem heartbeat (RNF-31, RF-34; CT-105, NFR-31; SPEC-014, seção 7.6). Só olha
 * conexões ativas e {@code online} de participações aprovadas em sessões em andamento (RN-06); a
 * que aguarda a troca de computador fica de fora (SPEC-028, Q-05). Cada conexão é desconectada na
 * própria transação, e a falha de uma não impede as demais. Nada além disso muda: a participação
 * continua aprovada (RN-10, TRN-10).
 */
@Service
public class DetectDisconnectionsUseCase {

  private static final Logger LOGGER = LoggerFactory.getLogger(DetectDisconnectionsUseCase.class);

  private final SessionMonitoring sessions;
  private final ParticipationStore store;
  private final ConnectionDisconnector disconnector;

  DetectDisconnectionsUseCase(
      SessionMonitoring sessions, ParticipationStore store, ConnectionDisconnector disconnector) {
    this.sessions = sessions;
    this.store = store;
    this.disconnector = disconnector;
  }

  /** Quantidade de conexões desconectadas por esta execução. */
  public int execute(Instant now) {
    var disconnected = 0;
    for (var session : sessions.findInProgressSessions()) {
      var approved =
          store.findBySession(session.sessionId()).stream()
              .filter(participation -> participation.status() == ParticipationStatus.APPROVED)
              .collect(Collectors.toMap(participation -> participation.id(), Function.identity()));
      for (var connection : activeOnlineConnections(approved)) {
        var participation = approved.get(connection.participationId());
        var reference =
            Presence.reference(
                connection.lastSignalAt(), session.startedAt(), participation.verifiedAt());
        if (!Presence.isLost(reference, now)) {
          continue;
        }
        try {
          if (disconnector.disconnect(connection.id(), now)) {
            disconnected++;
          }
        } catch (RuntimeException exception) {
          LOGGER.error(
              "Falha ao marcar a conexão {} como desconectada.", connection.id(), exception);
        }
      }
    }
    return disconnected;
  }

  /**
   * Conexões ativas e {@code online}: a conexão que aguarda a troca de computador ainda não é
   * monitorada e fica de fora (SPEC-028, seção 7.6, Q-05).
   */
  private List<Connection> activeOnlineConnections(Map<UUID, Participation> approved) {
    return store.findConnections(approved.keySet()).stream()
        .filter(Connection::isOpen)
        .collect(Collectors.groupingBy(Connection::participationId))
        .entrySet()
        .stream()
        .map(entry -> OpenConnections.of(approved.get(entry.getKey()), entry.getValue()).active())
        .flatMap(Optional::stream)
        .filter(Connection::isOnline)
        .toList();
  }
}
