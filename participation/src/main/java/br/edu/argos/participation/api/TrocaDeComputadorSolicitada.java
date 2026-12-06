package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O participante aprovado pediu ingresso em outro computador, e a conexão nova aguarda a
 * autorização do professor (API-Q-04; SPEC-028, seções 7.3 e 7.8). Publicado na transação do
 * pedido, também na repetição. Consumidores futuros: SSE (T21) e auditoria (T52).
 *
 * @param participantId {@code Usuarios.id} do participante
 * @param connectionId conexão que aguarda a autorização
 * @param computerId computador da conexão que aguarda
 */
public record TrocaDeComputadorSolicitada(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID connectionId,
    UUID computerId,
    Instant requestedAt) {

  public TrocaDeComputadorSolicitada {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(computerId, "computerId");
    Objects.requireNonNull(requestedAt, "requestedAt");
  }
}
