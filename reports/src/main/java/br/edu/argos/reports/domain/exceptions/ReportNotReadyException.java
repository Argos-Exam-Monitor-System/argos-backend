package br.edu.argos.reports.domain.exceptions;

/** Download de relatório que não está {@code ready}: {@code 409} (Q-06). */
public final class ReportNotReadyException extends ReportException {

  public ReportNotReadyException() {
    super("O relatório não está pronto.");
  }
}
