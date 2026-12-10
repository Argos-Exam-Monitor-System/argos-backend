package br.edu.argos.sessions.domain.exceptions;

/** Falha de uma regra da sessão, traduzida em ProblemDetail pela camada HTTP. */
public abstract sealed class SessionException extends RuntimeException
    permits SessionNotFoundException,
        SessionConflictException,
        PresetUnavailableException,
        DeadlineOutOfRangeException,
        UnregisteredUserException,
        AccessCodeUnavailableException {

  protected SessionException(String message) {
    super(message);
  }
}
