package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * O professor autorizou a troca de computador: a conexão antiga foi encerrada e a nova passou a ser
 * a ativa (API-Q-04, RF-23, RN-22; SPEC-028, seções 7.5 e 7.8). Publicado na transação da
 * autorização. O módulo {@code monitoring} grava o evento do servidor {@code
 * computer_switch_authorized}; SSE (T21) e auditoria (T52) podem ouvi-lo.
 *
 * @param participantId {@code Usuarios.id} do participante
 * @param previousConnectionId conexão encerrada pela troca
 * @param connectionId conexão autorizada
 * @param authorizedBy {@code Usuarios.id} do professor
 */
public record TrocaDeComputadorAutorizada(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID previousConnectionId,
    UUID connectionId,
    UUID authorizedBy,
    Instant authorizedAt) {

  public TrocaDeComputadorAutorizada {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(previousConnectionId, "previousConnectionId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(authorizedBy, "authorizedBy");
    Objects.requireNonNull(authorizedAt, "authorizedAt");
  }
}
