package br.edu.argos.reports.usecases;

import br.edu.argos.auth.api.SessionOwnerLookup;
import br.edu.argos.auth.api.SessionResource;
import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.reports.ports.ReportStore;
import br.edu.argos.sessions.api.SessionDirectory;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Dono da sessão de um relatório para a regra de acesso da SPEC-007, seção 7.6 (RN-11; SPEC-022,
 * Q-12): relatório → sessão → professor → {@code identity_subject}. Relatório inexistente responde
 * vazio, e o handler responde {@code 404}.
 */
@Component
class ReportOwners implements SessionOwnerLookup {

  private final ReportStore reports;
  private final SessionDirectory sessions;
  private final UserDirectory users;

  ReportOwners(ReportStore reports, SessionDirectory sessions, UserDirectory users) {
    this.reports = reports;
    this.sessions = sessions;
    this.users = users;
  }

  @Override
  public SessionResource resource() {
    return SessionResource.REPORT;
  }

  @Override
  public Optional<String> findOwnerSubject(UUID resourceId) {
    return reports
        .find(resourceId)
        .flatMap(report -> sessions.findSession(report.sessionId()))
        .flatMap(session -> users.findSubject(session.teacherId()));
  }
}
