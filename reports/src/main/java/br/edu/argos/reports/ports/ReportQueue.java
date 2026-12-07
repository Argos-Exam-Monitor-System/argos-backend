package br.edu.argos.reports.ports;

import br.edu.argos.reports.api.RelatorioSolicitado;

/**
 * Publica o pedido em {@code api.relatorios.gerar} com confirmação do broker (SPEC-022, seção 7.6,
 * P-03).
 */
public interface ReportQueue {

  /**
   * Publica e espera a confirmação.
   *
   * @throws IllegalStateException sem confirmação, com a mensagem devolvida ou com o broker fora: a
   *     publicação fica incompleta no registro e é reenviada (Q-13)
   */
  void publish(RelatorioSolicitado request);
}
