package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.UserProfile;
import br.edu.argos.participation.domain.Participation;
import java.time.Instant;
import java.util.List;

/**
 * Participação com o participante e as conexões, para a resposta da API (RF-20, RF-41).
 *
 * @param connections na ordem de ingresso, inclusive as encerradas (SPEC-013, Q-10)
 */
public record ParticipationDetails(
    Participation participation, UserProfile participant, List<ConnectionDetails> connections) {

  public ParticipationDetails {
    connections = List.copyOf(connections);
  }

  /** Instante do pedido mais recente: o ingresso da última conexão (SPEC-013, Q-10). */
  public Instant requestedAt() {
    return connections.isEmpty()
        ? participation.createdAt()
        : connections.getLast().connection().joinedAt();
  }
}
