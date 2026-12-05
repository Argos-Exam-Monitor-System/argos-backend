package br.edu.argos.participation.domain.exceptions;

/** O token não traz uma matrícula válida para registrar o usuário (403; SPEC-013, Q-12). */
public final class UnregisteredUserException extends ParticipationException {

  public UnregisteredUserException() {
    super("Não foi possível registrar o usuário: o token não traz uma matrícula válida.");
  }
}
