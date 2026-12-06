package br.edu.argos.monitoring.domain.exceptions;

/**
 * A conexão do lote não existe no consumo (SPEC-015, seção 7.5): falha comum, que segue as três
 * tentativas e vai para a DLQ.
 */
public final class UnknownConnectionException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public UnknownConnectionException() {
    super("Conexão do lote inexistente.");
  }
}
