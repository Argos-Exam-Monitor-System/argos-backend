package br.edu.argos.reports.domain.exceptions;

/**
 * PDF ausente, maior que o limite ou com SHA-256 diferente do gravado: {@code 500} sem bytes
 * (Q-06).
 */
public final class ReportFileCorruptedException extends ReportException {

  public ReportFileCorruptedException(String message) {
    super(message);
  }
}
