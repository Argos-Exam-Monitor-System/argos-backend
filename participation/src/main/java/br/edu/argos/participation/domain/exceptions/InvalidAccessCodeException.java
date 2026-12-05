package br.edu.argos.participation.domain.exceptions;

/**
 * Código inexistente, substituído ou de sessão finalizada (422). A mensagem é a mesma nos dois
 * casos (API-Q-05) e nunca traz o código digitado.
 */
public final class InvalidAccessCodeException extends ParticipationException {

  public InvalidAccessCodeException() {
    super("Código de ingresso inválido.");
  }
}
