package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.OpenConnections;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.ports.ParticipationStore;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Monta as participações com participante, conexões e computadores. */
@Component
class ParticipationDetailsLoader {

  private final ParticipationStore store;
  private final UserDirectory users;

  ParticipationDetailsLoader(ParticipationStore store, UserDirectory users) {
    this.store = store;
    this.users = users;
  }

  ParticipationDetails load(Participation participation) {
    return loadAll(List.of(participation)).getFirst();
  }

  List<ParticipationDetails> loadAll(List<Participation> participations) {
    if (participations.isEmpty()) {
      return List.of();
    }
    var connections =
        store.findConnections(participations.stream().map(Participation::id).toList()).stream()
            .collect(Collectors.groupingBy(Connection::participationId));
    var computers =
        store.findComputers(
            connections.values().stream()
                .flatMap(List::stream)
                .map(Connection::computerId)
                .collect(Collectors.toSet()));
    var profiles =
        users.findProfilesByIds(
            participations.stream().map(Participation::participantId).collect(Collectors.toSet()));
    return participations.stream()
        .map(
            participation -> {
              var profile = profiles.get(participation.participantId());
              if (profile == null) {
                throw new IllegalStateException("Participante sem registro em usuarios.");
              }
              var all = connections.getOrDefault(participation.id(), List.of());
              var open =
                  OpenConnections.of(
                      participation, all.stream().filter(Connection::isOpen).toList());
              var own =
                  all.stream()
                      .map(
                          connection ->
                              new ConnectionDetails(
                                  connection,
                                  computers.get(connection.computerId()),
                                  open.isAwaiting(connection.id())))
                      .toList();
              return new ParticipationDetails(participation, profile, own);
            })
        .toList();
  }
}
