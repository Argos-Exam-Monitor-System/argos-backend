package br.edu.argos.reports.domain;

/**
 * Estado da geração (RF-47; DER: {@code status_geracao_relatorio}). Só anda para frente: {@code
 * PENDING} → {@code PROCESSING} → {@code READY} ou {@code FAILED} (API-R-02).
 */
public enum ReportStatus {
  PENDING,
  PROCESSING,
  READY,
  FAILED;

  /** {@code READY} e {@code FAILED} encerram a geração. */
  public boolean isFinal() {
    return this == READY || this == FAILED;
  }
}
