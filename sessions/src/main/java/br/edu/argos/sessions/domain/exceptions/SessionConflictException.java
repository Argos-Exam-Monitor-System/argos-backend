package br.edu.argos.sessions.domain.exceptions;

/** A operação não cabe no estado atual da sessão (409). */
public final class SessionConflictException extends SessionException {

  public SessionConflictException(String message) {
    super(message);
  }
}
