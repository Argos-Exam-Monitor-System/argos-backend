package br.edu.argos.realtime.domain.exceptions;

/** Falhas das rotas da dashboard do {@code realtime} (SPEC-018). */
public abstract sealed class RealtimeException extends RuntimeException
    permits SessionNotFoundException,
        EventNotFoundException,
        NotAnAlertException,
        UnregisteredUserException {

  protected RealtimeException(String message) {
    super(message);
  }
}
