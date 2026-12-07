package br.edu.argos.reports.ports;

import br.edu.argos.reports.domain.PdfFile;
import java.util.Optional;
import java.util.UUID;

/**
 * Leitura da reserva de geração ({@code reservas_geracao_relatorio}, V5; {@code 0612-reservas})
 * para conferir o recibo das conclusões {@code ready} e {@code failed} (SPEC-022, seção 7.7, P-02).
 * Só leitura: a tabela é escrita pela reserva.
 */
public interface GenerationReceipts {

  /** Vazio quando o Serviço de Relatórios ainda não reservou o relatório. */
  Optional<Reservation> find(UUID reportId);

  /**
   * @param finalizationStarted a finalização (PDF temporário e metadados) já foi registrada
   * @param receipt recibo da conclusão autorizada, ou {@code null}
   * @param ready a conclusão autorizada é {@code ready}; {@code false} com recibo é {@code failed}
   * @param pdf o PDF registrado na finalização, ou {@code null}
   */
  record Reservation(boolean finalizationStarted, UUID receipt, boolean ready, PdfFile pdf) {}
}
