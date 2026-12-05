package br.edu.argos.sessions.domain.exceptions;

/** O usuário do token não pôde ser registrado como professor (SPEC-010, seção 7.4). */
public final class UnregisteredUserException extends SessionException {

  public UnregisteredUserException() {
    super("Usuário não registrado.");
  }
}
