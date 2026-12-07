package br.edu.argos.reports.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.api.ReportParticipationReader;
import br.edu.argos.reports.api.RelatorioSolicitado;
import br.edu.argos.reports.domain.Report;
import br.edu.argos.reports.domain.ReportType;
import br.edu.argos.reports.domain.exceptions.ParticipationNotInSessionException;
import br.edu.argos.reports.domain.exceptions.SessionNotFoundException;
import br.edu.argos.reports.domain.exceptions.UnregisteredUserException;
import br.edu.argos.reports.ports.ReportStore;
import br.edu.argos.sessions.api.SessionDirectory;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pedido de relatório (RF-45, RF-46, RF-47; SPEC-022, seção 7.2). Grava o relatório {@code pending}
 * e publica {@link RelatorioSolicitado} na mesma transação: a auditoria (T52), a publicação em
 * {@code api.relatorios.gerar} (7.6) e o stream (7.8) só acontecem depois do commit. A resposta não
 * espera o broker nem o Serviço de Relatórios (RNF-16).
 */
@Service
public class RequestReportUseCase {

  private final SessionDirectory sessions;
  private final ReportParticipationReader participations;
  private final UserDirectory users;
  private final ReportStore reports;
  private final ApplicationEventPublisher events;

  RequestReportUseCase(
      SessionDirectory sessions,
      ReportParticipationReader participations,
      UserDirectory users,
      ReportStore reports,
      ApplicationEventPublisher events) {
    this.sessions = sessions;
    this.participations = participations;
    this.users = users;
    this.reports = reports;
    this.events = events;
  }

  /**
   * Cada pedido cria um relatório novo, com id próprio, em qualquer estado da sessão (Q-01, Q-02).
   * O tipo e a presença de {@code participationId} já foram validados na borda (DER-011).
   */
  @Transactional
  public Report execute(UUID sessionId, ReportType type, UUID participationId) {
    if (sessions.findSession(sessionId).isEmpty()) {
      throw new SessionNotFoundException();
    }
    if (type == ReportType.INDIVIDUAL
        && participations.findReportParticipation(sessionId, participationId).isEmpty()) {
      throw new ParticipationNotInSessionException();
    }
    var requester = users.registerCurrentUser().orElseThrow(UnregisteredUserException::new);
    var report =
        Report.requested(
            UUID.randomUUID(),
            sessionId,
            type == ReportType.INDIVIDUAL ? participationId : null,
            type,
            requester.id(),
            ReportClock.now());
    reports.insert(report);
    events.publishEvent(ReportEvents.requested(report));
    return report;
  }
}
