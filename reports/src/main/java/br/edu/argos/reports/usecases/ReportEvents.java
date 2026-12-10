package br.edu.argos.reports.usecases;

import br.edu.argos.reports.api.RelatorioAtualizado;
import br.edu.argos.reports.api.RelatorioSolicitado;
import br.edu.argos.reports.domain.Report;
import br.edu.argos.reports.domain.ReportType;
import java.time.Instant;

/** Eventos de {@code reports :: api} a partir do relatório (SPEC-022, seções 7.2 e 7.8). */
final class ReportEvents {

  private ReportEvents() {}

  static RelatorioSolicitado requested(Report report) {
    return new RelatorioSolicitado(
        report.id(),
        report.sessionId(),
        report.participationId(),
        type(report.type()),
        report.requestedBy(),
        report.requestedAt());
  }

  /** Só para os estados alcançados pela conclusão. */
  static RelatorioAtualizado updated(Report report, Instant occurredAt) {
    return new RelatorioAtualizado(
        report.id(),
        report.sessionId(),
        report.participationId(),
        type(report.type()),
        switch (report.status()) {
          case PROCESSING -> RelatorioAtualizado.Status.processing;
          case READY -> RelatorioAtualizado.Status.ready;
          case FAILED -> RelatorioAtualizado.Status.failed;
          case PENDING -> throw new IllegalArgumentException("O pedido é avisado na criação.");
        },
        occurredAt);
  }

  private static RelatorioSolicitado.Type type(ReportType type) {
    return type == ReportType.GENERAL
        ? RelatorioSolicitado.Type.general
        : RelatorioSolicitado.Type.individual;
  }
}
