package br.edu.argos.participation.domain.exceptions;

/** A operação não cabe no estado atual da participação ou da sessão (409). */
public final class ParticipationConflictException extends ParticipationException {

  public ParticipationConflictException(String message) {
    super(message);
  }
}
