package br.edu.argos.participation.domain.exceptions;

/** Falha de uma regra da participação, traduzida em ProblemDetail pela camada HTTP. */
public abstract sealed class ParticipationException extends RuntimeException
    permits ParticipationNotFoundException,
        ParticipationConflictException,
        InvalidAccessCodeException,
        UnregisteredUserException,
        NotParticipationOwnerException {

  protected ParticipationException(String message) {
    super(message);
  }
}
