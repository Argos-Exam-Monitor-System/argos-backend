package br.edu.argos.reports.http.mappers;

import br.edu.argos.reports.domain.Report;
import br.edu.argos.reports.domain.ReportType;
import br.edu.argos.reports.http.dto.ReportDtos;
import br.edu.argos.reports.http.dto.SharedSchemas;

/** Relatório do domínio no formato do contrato v1 (SPEC-022, seção 7.4, Q-05). */
public final class ReportHttpMapper {

  private ReportHttpMapper() {}

  public static ReportType type(SharedSchemas.ReportType type) {
    return type == SharedSchemas.ReportType.general ? ReportType.GENERAL : ReportType.INDIVIDUAL;
  }

  public static ReportDtos.Report toDto(Report report) {
    var pdf = report.pdf();
    return new ReportDtos.Report(
        report.id(),
        report.sessionId(),
        report.participationId(),
        report.type() == ReportType.GENERAL
            ? SharedSchemas.ReportType.general
            : SharedSchemas.ReportType.individual,
        switch (report.status()) {
          case PENDING -> SharedSchemas.ReportStatus.pending;
          case PROCESSING -> SharedSchemas.ReportStatus.processing;
          case READY -> SharedSchemas.ReportStatus.ready;
          case FAILED -> SharedSchemas.ReportStatus.failed;
        },
        report.requestedBy(),
        report.requestedAt(),
        report.processingStartedAt(),
        report.generatedAt(),
        pdf == null ? null : pdf.pages(),
        pdf == null ? null : pdf.sha256(),
        report.error());
  }
}
