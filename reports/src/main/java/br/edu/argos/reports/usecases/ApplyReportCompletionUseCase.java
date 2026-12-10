package br.edu.argos.reports.usecases;

import br.edu.argos.reports.domain.Report;
import br.edu.argos.reports.domain.ReportCompletion;
import br.edu.argos.reports.domain.exceptions.InvalidCompletionException;
import br.edu.argos.reports.ports.GenerationReceipts;
import br.edu.argos.reports.ports.ReportStore;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aplica uma mensagem de {@code api.relatorios.concluidos} (RF-47, MQ-012; SPEC-022, seção 7.7). O
 * relatório fica travado durante a transação; o estado só anda para frente e a repetição é ignorada
 * (API-R-02). {@code ready} e {@code failed} só valem com o recibo da reserva de geração (P-02).
 * Cada transição aplicada publica {@link br.edu.argos.reports.api.RelatorioAtualizado} (Q-10).
 */
@Service
public class ApplyReportCompletionUseCase {

  private final ReportStore reports;
  private final GenerationReceipts receipts;
  private final ApplicationEventPublisher events;

  ApplyReportCompletionUseCase(
      ReportStore reports, GenerationReceipts receipts, ApplicationEventPublisher events) {
    this.reports = reports;
    this.receipts = receipts;
    this.events = events;
  }

  public enum Result {
    APPLIED,
    IGNORED
  }

  /**
   * @throws InvalidCompletionException relatório inexistente, chave do PDF diferente da esperada ou
   *     recibo que não confere: a mensagem vai para a DLQ
   */
  @Transactional
  public Result execute(ReportCompletion completion) {
    var report =
        reports
            .findForUpdate(completion.reportId())
            .orElseThrow(() -> new InvalidCompletionException("Relatório inexistente."));
    if (completion.pdf() != null
        && !completion.pdf().storageKey().equals(report.expectedStorageKey())) {
      throw new InvalidCompletionException("Chave do PDF diferente da esperada.");
    }
    var now = ReportClock.now();
    var changed = report.apply(completion, now);
    if (changed.isEmpty()) {
      return Result.IGNORED;
    }
    checkReceipt(report, completion);
    reports.update(changed.get());
    events.publishEvent(ReportEvents.updated(changed.get(), now));
    return Result.APPLIED;
  }

  /**
   * P-02: {@code ready} exige o recibo de uma conclusão {@code ready} da reserva, com o mesmo PDF
   * da finalização; {@code failed} com recibo exige o de uma conclusão {@code failed}; {@code
   * failed} sem recibo só vale se a reserva não começou a finalizar.
   */
  private void checkReceipt(Report report, ReportCompletion completion) {
    var reservation = receipts.find(report.id());
    switch (completion.outcome()) {
      case PROCESSING -> {
        // Sem recibo: o processing só anuncia o início.
      }
      case READY -> {
        var valid =
            completion.receipt() != null
                && reservation
                    .filter(r -> completion.receipt().equals(r.receipt()))
                    .filter(r -> r.ready() && completion.pdf().equals(r.pdf()))
                    .isPresent();
        if (!valid) {
          throw new InvalidCompletionException("Recibo do ready não confere com a reserva.");
        }
      }
      case FAILED -> {
        var valid =
            completion.receipt() == null
                ? reservation.map(r -> !r.finalizationStarted() && r.receipt() == null).orElse(true)
                : reservation
                    .filter(r -> completion.receipt().equals(r.receipt()) && !r.ready())
                    .isPresent();
        if (!valid) {
          throw new InvalidCompletionException("Recibo do failed não confere com a reserva.");
        }
      }
    }
  }
}
