package br.edu.argos.reports.usecases;

import br.edu.argos.reports.domain.Report;
import br.edu.argos.reports.domain.exceptions.ReportNotFoundException;
import br.edu.argos.reports.ports.ReportStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Estado do relatório (RF-47, CT-065; SPEC-022, seção 7.4). */
@Service
public class GetReportUseCase {

  private final ReportStore reports;

  GetReportUseCase(ReportStore reports) {
    this.reports = reports;
  }

  @Transactional(readOnly = true)
  public Report execute(UUID reportId) {
    return reports.find(reportId).orElseThrow(ReportNotFoundException::new);
  }
}
