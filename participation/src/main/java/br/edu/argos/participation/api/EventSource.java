package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Contexto de uma conexão que envia eventos (SPEC-015, seção 7.1, P-05): a participação, a sessão e
 * os limites da janela de ocorrência (RNF-24; seção 7.3).
 *
 * @param sessionStartedAt início da sessão; vazio antes de iniciar
 * @param connectionEndedAt fim da conexão (saída, recusa ou fim da sessão); vazio se aberta
 */
public record EventSource(
    UUID connectionId,
    UUID participationId,
    UUID sessionId,
    Instant sessionStartedAt,
    Instant connectionEndedAt) {

  public EventSource {
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
  }
}
