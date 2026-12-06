package br.edu.argos.realtime.domain.exceptions;

/** O usuário do token não está registrado em {@code Usuarios}: {@code 403}. */
public final class UnregisteredUserException extends RealtimeException {

  public UnregisteredUserException() {
    super("Usuário não registrado.");
  }
}
