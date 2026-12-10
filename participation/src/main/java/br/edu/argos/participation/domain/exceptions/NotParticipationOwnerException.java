package br.edu.argos.participation.domain.exceptions;

/** A participação é de outro participante (403; SPEC-013, seção 7.6). */
public final class NotParticipationOwnerException extends ParticipationException {

  public NotParticipationOwnerException() {
    super("A participação é de outro participante.");
  }
}
