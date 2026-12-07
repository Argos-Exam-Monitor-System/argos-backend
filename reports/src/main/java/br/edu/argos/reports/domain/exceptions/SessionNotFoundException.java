package br.edu.argos.reports.domain.exceptions;

/** Sessão inexistente: {@code 404}. */
public final class SessionNotFoundException extends ReportException {

  public SessionNotFoundException() {
    super("Sessão inexistente.");
  }
}
