package br.edu.argos.reports.domain.exceptions;

/** Relatório inexistente: {@code 404}. */
public final class ReportNotFoundException extends ReportException {

  public ReportNotFoundException() {
    super("Relatório inexistente.");
  }
}
