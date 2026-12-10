package br.edu.argos.reports.usecases;

import br.edu.argos.reports.domain.Report;
import br.edu.argos.reports.domain.exceptions.SessionNotFoundException;
import br.edu.argos.reports.ports.ReportStore;
import br.edu.argos.sessions.api.SessionDirectory;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Relatórios da sessão, do mais novo para o mais antigo (SPEC-022, seção 7.3, Q-04). */
@Service
public class ListReportsUseCase {

  private final SessionDirectory sessions;
  private final ReportStore reports;

  ListReportsUseCase(SessionDirectory sessions, ReportStore reports) {
    this.sessions = sessions;
    this.reports = reports;
  }

  @Transactional(readOnly = true)
  public List<Report> execute(UUID sessionId) {
    if (sessions.findSession(sessionId).isEmpty()) {
      throw new SessionNotFoundException();
    }
    return reports.findBySession(sessionId);
  }
}
