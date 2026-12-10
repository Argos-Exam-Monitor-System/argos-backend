package br.edu.argos.reports.messaging;

import br.edu.argos.reports.api.RelatorioSolicitado;
import br.edu.argos.reports.ports.ReportQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Externaliza {@link RelatorioSolicitado} em {@code api.relatorios.gerar} pelo registro de
 * publicações do Spring Modulith (B3; SPEC-022, seção 7.6, P-03): depois do commit, fora da
 * requisição, com confirmação do broker. Se a publicação falhar, a exceção deixa a publicação
 * incompleta no registro, e {@link ReportPublicationRetry} a reenvia (Q-13). O Serviço de
 * Relatórios é idempotente por {@code report_id}, então um reenvio depois de uma confirmação
 * perdida não gera dois PDFs.
 */
@Component
class ReportRequestPublisher {

  /** Identifica as publicações deste ouvinte no registro, para o reenvio. */
  static final String ID = "reports.request-publisher";

  private static final Logger LOG = LoggerFactory.getLogger(ReportRequestPublisher.class);

  private final ReportQueue queue;

  ReportRequestPublisher(ReportQueue queue) {
    this.queue = queue;
  }

  @ApplicationModuleListener(id = ID, readOnlyTransaction = true)
  void on(RelatorioSolicitado request) {
    try {
      queue.publish(request);
    } catch (IllegalStateException failure) {
      // A porta relança: a publicação fica incompleta no registro (Q-13).
      LOG.warn(
          "Pedido do relatório {} não publicado ({}); será reenviado.",
          request.reportId(),
          failure.getMessage());
      throw failure;
    }
  }
}
