package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O mesmo participante está em dois clientes: uma conexão da participação aprovada passou a dar
 * sinal enquanto a outra conexão aberta também dava (RF-34, RN-19; CT-052; SPEC-028, seção 7.7).
 * Publicado na transação do pedido ou do heartbeat. O módulo {@code monitoring} grava o alerta
 * {@code simultaneous_connection}. Não é conclusão de fraude (RN-08).
 *
 * @param participantId {@code Usuarios.id} do participante
 * @param connectionId conexão que passou a dar sinal
 * @param otherConnectionId a outra conexão aberta, que já dava sinal
 */
public record ConexaoSimultanea(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID connectionId,
    UUID otherConnectionId,
    Instant detectedAt) {

  public ConexaoSimultanea {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(otherConnectionId, "otherConnectionId");
    Objects.requireNonNull(detectedAt, "detectedAt");
  }
}
