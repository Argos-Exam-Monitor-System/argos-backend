package br.edu.argos.sessions.domain.exceptions;

/** Sessão inexistente. */
public final class SessionNotFoundException extends SessionException {

  public SessionNotFoundException() {
    super("Sessão inexistente.");
  }
}
