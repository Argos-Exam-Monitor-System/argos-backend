package br.edu.argos.reports.domain.exceptions;

/** Participação inexistente ou de outra sessão: {@code 422} no campo {@code participation_id}. */
public final class ParticipationNotInSessionException extends ReportException {

  public ParticipationNotInSessionException() {
    super("A participação não pertence à sessão.");
  }
}
