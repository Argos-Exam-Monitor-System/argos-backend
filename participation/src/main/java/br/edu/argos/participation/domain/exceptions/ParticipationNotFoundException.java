package br.edu.argos.participation.domain.exceptions;

/** Participação ou sessão inexistente (404). */
public final class ParticipationNotFoundException extends ParticipationException {

  public ParticipationNotFoundException() {
    super("Participação ou sessão inexistente.");
  }
}
