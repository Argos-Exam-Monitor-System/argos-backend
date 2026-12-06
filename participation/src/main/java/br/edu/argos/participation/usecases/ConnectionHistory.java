package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.ports.ParticipationStore;
import java.util.List;

/** Conexões de uma participação ao longo do tempo (SPEC-013, Q-06; SPEC-014, Q-05; SPEC-028). */
final class ConnectionHistory {

  private ConnectionHistory() {}

  /**
   * A conexão encerrada foi substituída: a participação tem outra conexão aberta (troca de
   * computador autorizada ou pedido de troca abandonado; SPEC-028) ou uma conexão mais recente
   * (pedido em outro computador). A encerrada que ainda é a mais recente, sem nenhuma aberta
   * (recusa, saída ou fim da sessão), continua respondendo. Conexão aberta nunca é substituída.
   */
  static boolean isReplaced(ParticipationStore store, Connection connection) {
    if (connection.isOpen()) {
      return false;
    }
    List<Connection> all = store.findConnections(List.of(connection.participationId()));
    return all.isEmpty()
        || !all.getLast().id().equals(connection.id())
        || all.stream().anyMatch(Connection::isOpen);
  }
}
