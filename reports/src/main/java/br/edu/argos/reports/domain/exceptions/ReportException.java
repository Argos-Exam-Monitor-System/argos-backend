package br.edu.argos.reports.domain.exceptions;

/** Falhas das rotas dos relatórios (SPEC-022, seções 7.2 a 7.5). */
public abstract sealed class ReportException extends RuntimeException
    permits SessionNotFoundException,
        ReportNotFoundException,
        ParticipationNotInSessionException,
        ReportNotReadyException,
        UnregisteredUserException,
        ReportFileUnavailableException,
        ReportFileCorruptedException {

  protected ReportException(String message) {
    super(message);
  }

  protected ReportException(String message, Throwable cause) {
    super(message, cause);
  }
}
