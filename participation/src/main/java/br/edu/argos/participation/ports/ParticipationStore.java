package br.edu.argos.participation.ports;

import br.edu.argos.participation.domain.Computer;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.Participation;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Armazenamento das participações, conexões e computadores. */
public interface ParticipationStore {

  Optional<Participation> find(UUID id);

  /**
   * Participação com bloqueio de escrita até o fim da transação, para que aprovação, recusa, novo
   * pedido e saída simultâneos não se sobreponham.
   */
  Optional<Participation> findForUpdate(UUID id);

  /**
   * Grava a participação candidata quando o par (sessão, participante) ainda não tem uma (DER-004)
   * e devolve a participação do par, com bloqueio. A devolvida é a candidata quando ela foi
   * gravada.
   */
  Participation lockOrCreate(Participation candidate);

  /** Grava o novo estado de uma participação existente. */
  void save(Participation participation);

  /** Participações da sessão, na ordem de chegada. */
  List<Participation> findBySession(UUID sessionId);

  /** Participações pendentes e aprovadas da sessão, com bloqueio. */
  List<Participation> findOpenBySessionForUpdate(UUID sessionId);

  /** Conexões das participações, na ordem de ingresso. */
  List<Connection> findConnections(Collection<UUID> participationIds);

  /** Conexões ainda não encerradas da participação, na ordem de ingresso. */
  List<Connection> findOpenConnections(UUID participationId);

  /** Conexão pelo id, sem bloqueio, para a autorização do lote de eventos (SPEC-015). */
  Optional<Connection> findConnection(UUID id);

  /** Conexão pelo id, com bloqueio de escrita até o fim da transação (SPEC-014, Q-06). */
  Optional<Connection> findConnectionForUpdate(UUID id);

  /** Conexões abertas e {@code online} das participações (SPEC-014, seção 7.6). */
  List<Connection> findOnlineConnections(Collection<UUID> participationIds);

  /** Grava a conexão nova ou o novo estado da existente. */
  void saveConnection(Connection connection);

  /**
   * Computador do hash (DER-002): gravado se ainda não existe; se já existe, o nome do host passa a
   * ser o informado (SPEC-013, Q-11).
   */
  Computer identifyComputer(Computer candidate);

  Map<UUID, Computer> findComputers(Collection<UUID> ids);
}
