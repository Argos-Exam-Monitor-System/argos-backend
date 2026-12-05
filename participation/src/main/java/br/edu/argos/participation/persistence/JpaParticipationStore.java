package br.edu.argos.participation.persistence;

import br.edu.argos.participation.domain.Computer;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.persistence.entities.Conexao;
import br.edu.argos.participation.persistence.entities.TipoStatusConexao;
import br.edu.argos.participation.persistence.entities.TipoStatusParticipacao;
import br.edu.argos.participation.persistence.mappers.ParticipationEntityMapper;
import br.edu.argos.participation.persistence.repositories.ComputadorRepository;
import br.edu.argos.participation.persistence.repositories.ConexaoRepository;
import br.edu.argos.participation.persistence.repositories.ParticipacaoRepository;
import br.edu.argos.participation.ports.ParticipationStore;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

/** Participações, conexões e computadores nas tabelas da T06 (DER rev. 3). */
@Repository
class JpaParticipationStore implements ParticipationStore {

  private static final Set<TipoStatusParticipacao> OPEN =
      Set.of(
          ParticipationEntityMapper.status(ParticipationStatus.PENDING),
          ParticipationEntityMapper.status(ParticipationStatus.APPROVED));

  private final ParticipacaoRepository participations;
  private final ConexaoRepository connections;
  private final ComputadorRepository computers;
  private final EntityManager entityManager;

  JpaParticipationStore(
      ParticipacaoRepository participations,
      ConexaoRepository connections,
      ComputadorRepository computers,
      EntityManager entityManager) {
    this.participations = participations;
    this.connections = connections;
    this.computers = computers;
    this.entityManager = entityManager;
  }

  @Override
  public Optional<Participation> find(UUID id) {
    return participations.findById(id).map(ParticipationEntityMapper::toDomain);
  }

  @Override
  public Optional<Participation> findForUpdate(UUID id) {
    return participations.findForUpdate(id).map(ParticipationEntityMapper::toDomain);
  }

  @Override
  public Participation lockOrCreate(Participation candidate) {
    participations.insertPendingIfAbsent(
        candidate.id(),
        candidate.sessionId(),
        candidate.participantId(),
        candidate.noticeAcceptedAt(),
        candidate.lateEntry(),
        candidate.createdAt());
    return participations
        .findBySessionAndParticipantForUpdate(candidate.sessionId(), candidate.participantId())
        .map(ParticipationEntityMapper::toDomain)
        .orElseThrow(() -> new IllegalStateException("Participação não gravada."));
  }

  @Override
  public void save(Participation participation) {
    var entity =
        participations
            .findById(participation.id())
            .orElseThrow(() -> new IllegalStateException("Participação inexistente."));
    ParticipationEntityMapper.apply(participation, entity);
  }

  @Override
  public List<Participation> findBySession(UUID sessionId) {
    return participations.findBySession(sessionId).stream()
        .map(ParticipationEntityMapper::toDomain)
        .toList();
  }

  @Override
  public List<Participation> findOpenBySessionForUpdate(UUID sessionId) {
    return participations.findBySessionAndStatesForUpdate(sessionId, OPEN).stream()
        .map(ParticipationEntityMapper::toDomain)
        .toList();
  }

  @Override
  public List<Connection> findConnections(Collection<UUID> participationIds) {
    if (participationIds.isEmpty()) {
      return List.of();
    }
    return connections.findByParticipations(Set.copyOf(participationIds)).stream()
        .map(ParticipationEntityMapper::toDomain)
        .toList();
  }

  @Override
  public List<Connection> findOpenConnections(UUID participationId) {
    return connections.findOpenByParticipation(participationId).stream()
        .map(ParticipationEntityMapper::toDomain)
        .toList();
  }

  @Override
  public Optional<Connection> findConnection(UUID id) {
    return connections.findById(id).map(ParticipationEntityMapper::toDomain);
  }

  @Override
  public Optional<Connection> findConnectionForUpdate(UUID id) {
    return connections.findForUpdate(id).map(ParticipationEntityMapper::toDomain);
  }

  @Override
  public List<Connection> findOnlineConnections(Collection<UUID> participationIds) {
    if (participationIds.isEmpty()) {
      return List.of();
    }
    return connections
        .findOnlineByParticipations(Set.copyOf(participationIds), TipoStatusConexao.online)
        .stream()
        .map(ParticipationEntityMapper::toDomain)
        .toList();
  }

  @Override
  public void saveConnection(Connection connection) {
    connections
        .findById(connection.id())
        .ifPresentOrElse(
            entity -> ParticipationEntityMapper.apply(connection, entity),
            () ->
                entityManager.persist(
                    ParticipationEntityMapper.apply(
                        connection,
                        new Conexao(
                            connection.id(),
                            connection.participationId(),
                            connection.computerId(),
                            connection.joinedAt()))));
  }

  @Override
  public Computer identifyComputer(Computer candidate) {
    computers.insertIfAbsent(
        candidate.id(), candidate.idHash(), candidate.hostname(), candidate.createdAt());
    var entity =
        computers
            .findByIdentificadorHash(candidate.idHash())
            .orElseThrow(() -> new IllegalStateException("Computador não gravado."));
    if (!entity.getNomeHost().equals(candidate.hostname())) {
      entity.setNomeHost(candidate.hostname());
    }
    return ParticipationEntityMapper.toDomain(entity);
  }

  @Override
  public Map<UUID, Computer> findComputers(Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return computers.findAllById(Set.copyOf(ids)).stream()
        .map(ParticipationEntityMapper::toDomain)
        .collect(Collectors.toUnmodifiableMap(Computer::id, Function.identity()));
  }
}
