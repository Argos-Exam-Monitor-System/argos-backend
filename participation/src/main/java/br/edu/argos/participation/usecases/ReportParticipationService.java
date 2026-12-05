package br.edu.argos.participation.usecases;

import br.edu.argos.participation.api.ReportParticipationReader;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.ports.ParticipationStore;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class ReportParticipationService implements ReportParticipationReader {
  private final ParticipationStore store;

  ReportParticipationService(ParticipationStore store) {
    this.store = store;
  }

  @Override
  public List<Details> findReportParticipations(UUID sessionId) {
    return withConnections(store.findBySession(sessionId));
  }

  @Override
  public Optional<Details> findReportParticipation(UUID sessionId, UUID participationId) {
    return store
        .find(participationId)
        .filter(participation -> participation.sessionId().equals(sessionId))
        .map(participation -> withConnections(List.of(participation)).getFirst());
  }

  private List<Details> withConnections(List<Participation> participations) {
    if (participations.isEmpty()) {
      return List.of();
    }
    var connections =
        store.findConnections(participations.stream().map(Participation::id).toList());
    var computers = store.findComputers(connections.stream().map(Connection::computerId).toList());
    var history =
        connections.stream()
            .sorted(Comparator.comparing(Connection::joinedAt).thenComparing(Connection::id))
            .collect(
                Collectors.groupingBy(
                    Connection::participationId,
                    Collectors.mapping(
                        connection ->
                            new ComputerConnection(
                                connection.id(),
                                connection.computerId(),
                                computers.get(connection.computerId()).hostname(),
                                connection.joinedAt(),
                                connection.endedAt()),
                        Collectors.toUnmodifiableList())));
    return participations.stream()
        .sorted(Comparator.comparing(Participation::createdAt).thenComparing(Participation::id))
        .map(
            participation ->
                new Details(
                    participation.id(),
                    participation.participantId(),
                    Status.valueOf(participation.status().name()),
                    participation.lateEntry(),
                    participation.endedAt(),
                    history.getOrDefault(participation.id(), List.of())))
        .toList();
  }
}
