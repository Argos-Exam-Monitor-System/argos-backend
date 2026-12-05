package br.edu.argos.sessions.domain.exceptions;

/** Horário-limite no passado ou mais de 4 h depois do início (PT-PD-14), com erro 400. */
public final class DeadlineOutOfRangeException extends SessionException {

  public static final String PAST = "deve ser uma data futura";
  public static final String TOO_LATE = "o horário-limite deve ser no máximo 4 h depois do início";

  public DeadlineOutOfRangeException(String message) {
    super(message);
  }
}
