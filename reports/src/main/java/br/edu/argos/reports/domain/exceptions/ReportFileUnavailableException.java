package br.edu.argos.reports.domain.exceptions;

/** MinIO fora do ar ou sem configuração: {@code 503} com {@code Retry-After} (Q-06). */
public final class ReportFileUnavailableException extends ReportException {

  public ReportFileUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
