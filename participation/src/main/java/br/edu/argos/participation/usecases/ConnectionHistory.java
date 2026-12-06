package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.ports.ParticipationStore;
import java.util.List;

/** Conexões de uma participação ao longo do tempo (SPEC-013, Q-06; SPEC-014, Q-05). */
final class ConnectionHistory {

  private ConnectionHistory() {}

  /**
   * A conexão é a mais recente da participação. Uma conexão encerrada que ainda é a mais recente
   * (recusa, saída ou fim da sessão) continua respondendo; a substituída por outra, não.
   */
  static boolean isLatest(ParticipationStore store, Connection connection) {
    List<Connection> all = store.findConnections(List.of(connection.participationId()));
    return !all.isEmpty() && all.getLast().id().equals(connection.id());
  }
}
