package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O heartbeat informou uma última sequência menor que a informada antes (CT-097; SPEC-015, seção
 * 7.9, Q-10): o cliente perdeu o fim da fila local, por exemplo depois de um reinício. Publicado na
 * transação do heartbeat; o módulo {@code monitoring} grava {@code event_chain_broken}. É indício
 * para análise, não conclusão de fraude (RN-17, RN-08).
 */
public record SequenciaRegredida(
    UUID participationId,
    UUID sessionId,
    UUID connectionId,
    long previousLastSequence,
    long reportedLastSequence,
    Instant detectedAt) {

  public SequenciaRegredida {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(detectedAt, "detectedAt");
    if (reportedLastSequence >= previousLastSequence) {
      throw new IllegalArgumentException("A sequência informada não recuou.");
    }
  }
}
