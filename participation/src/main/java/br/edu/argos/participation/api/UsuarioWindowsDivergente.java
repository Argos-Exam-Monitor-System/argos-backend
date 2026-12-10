package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Uma conexão passou a ter usuário do Windows diferente da matrícula do SUAP (RF-05, RN-05A;
 * SPEC-013, seção 7.4). Publicado uma vez por conexão, na transação do pedido, para que o módulo
 * {@code monitoring} grave o alerta do servidor {@code windows_user_mismatch} (PT-PD-01). Só esse
 * ouvinte, síncrono, recebe o usuário do Windows; os demais eventos não o carregam.
 *
 * @param windowsUser usuário do Windows como o cliente enviou
 */
public record UsuarioWindowsDivergente(
    UUID participationId,
    UUID sessionId,
    UUID connectionId,
    String windowsUser,
    Instant detectedAt) {

  public UsuarioWindowsDivergente {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(windowsUser, "windowsUser");
    Objects.requireNonNull(detectedAt, "detectedAt");
  }
}
