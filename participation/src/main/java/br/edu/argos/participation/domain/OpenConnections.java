package br.edu.argos.participation.domain;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Conexões abertas de uma participação, na ordem de ingresso (SPEC-028, seção 7.2, P-01 opção a).
 * Numa participação aprovada, a mais antiga é a ativa, a monitorada; qualquer outra aguarda a
 * autorização da troca de computador pelo professor (API-Q-04, RN-22). Há no máximo duas: a
 * aprovação exige uma única aberta (SPEC-013, Q-06), a autorização encerra a ativa e um novo pedido
 * de troca encerra a que aguardava. Em participação pendente, a única aberta é a do pedido.
 */
public record OpenConnections(ParticipationStatus status, List<Connection> open) {

  public OpenConnections {
    Objects.requireNonNull(status, "status");
    open = List.copyOf(open);
    if (open.stream().anyMatch(connection -> !connection.isOpen())) {
      throw new IllegalArgumentException("Só conexões abertas.");
    }
  }

  public static OpenConnections of(Participation participation, List<Connection> open) {
    return new OpenConnections(participation.status(), open);
  }

  /** A conexão monitorada: a aberta mais antiga. */
  public Optional<Connection> active() {
    return open.isEmpty() ? Optional.empty() : Optional.of(open.getFirst());
  }

  /** A conexão de outro computador que aguarda a autorização da troca. */
  public Optional<Connection> awaiting() {
    if (status != ParticipationStatus.APPROVED || open.size() < 2) {
      return Optional.empty();
    }
    return Optional.of(open.getLast());
  }

  /**
   * A conexão aguarda a autorização da troca: aberta, não é a ativa e a participação é aprovada.
   */
  public boolean isAwaiting(UUID connectionId) {
    return awaiting().map(connection -> connection.id().equals(connectionId)).orElse(false);
  }

  /**
   * A outra conexão aberta da participação aprovada: a que aguarda, para a ativa, e a ativa, para a
   * que aguarda (conexão simultânea; SPEC-028, seção 7.7).
   */
  public Optional<Connection> otherThan(UUID connectionId) {
    if (awaiting().isEmpty()
        || open.stream().noneMatch(connection -> connection.id().equals(connectionId))) {
      return Optional.empty();
    }
    return open.stream().filter(connection -> !connection.id().equals(connectionId)).findFirst();
  }
}
