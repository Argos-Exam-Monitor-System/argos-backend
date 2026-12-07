package br.edu.argos.reports.domain.exceptions;

/**
 * Mensagem de {@code api.relatorios.concluidos} que não tem como ser aplicada: ilegível, de
 * relatório inexistente, com a chave do PDF errada ou recusada pela conferência do recibo
 * (SPEC-022, seção 7.7, P-02). Vai direto para a DLQ.
 */
public final class InvalidCompletionException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public InvalidCompletionException(String message) {
    super(message);
  }
}
