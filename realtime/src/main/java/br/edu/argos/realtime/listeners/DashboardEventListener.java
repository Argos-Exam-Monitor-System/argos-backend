package br.edu.argos.realtime.listeners;

import br.edu.argos.monitoring.api.AlertaAnalisado;
import br.edu.argos.monitoring.api.AlertaGerado;
import br.edu.argos.monitoring.api.RegistroGravado;
import br.edu.argos.participation.api.IngressoSolicitado;
import br.edu.argos.participation.api.ParticipanteAprovado;
import br.edu.argos.participation.api.ParticipanteDesconectado;
import br.edu.argos.participation.api.ParticipanteReconectado;
import br.edu.argos.participation.api.ParticipanteRecusado;
import br.edu.argos.participation.api.ParticipanteRetirado;
import br.edu.argos.participation.api.ParticipanteSaiu;
import br.edu.argos.participation.api.TrocaDeComputadorAutorizada;
import br.edu.argos.participation.api.TrocaDeComputadorSolicitada;
import br.edu.argos.realtime.ports.DashboardPublisher;
import br.edu.argos.realtime.usecases.DashboardUpdate;
import br.edu.argos.realtime.usecases.DashboardUpdate.ParticipantChange;
import br.edu.argos.realtime.usecases.DashboardUpdate.ParticipationStatus;
import br.edu.argos.realtime.usecases.DashboardUpdate.ReportStatus;
import br.edu.argos.realtime.usecases.DashboardUpdate.ReportType;
import br.edu.argos.realtime.usecases.DashboardUpdate.ReportUpdate;
import br.edu.argos.realtime.usecases.DashboardUpdate.SessionChange;
import br.edu.argos.realtime.usecases.DashboardUpdates;
import br.edu.argos.realtime.usecases.SessionLanes;
import br.edu.argos.reports.api.RelatorioAtualizado;
import br.edu.argos.reports.api.RelatorioSolicitado;
import br.edu.argos.sessions.api.CodigoRegenerado;
import br.edu.argos.sessions.api.HorarioLimiteAlterado;
import br.edu.argos.sessions.api.SessaoEncerrada;
import br.edu.argos.sessions.api.SessaoIniciada;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Transforma os eventos internos em mensagens do stream (SPEC-018, seções 7.3 e 7.4, Q-01 e Q-05).
 * Os ouvintes são síncronos e só agendam o envio para depois do commit da transação que publicou o
 * evento; sem transação, o envio sai na hora. Não usam o registro de publicações do Spring
 * Modulith, porque o stream é efêmero: se a transação desfizer, nada é enviado. A montagem (com
 * consultas) e o envio acontecem fora da transação, na fila da sessão ({@link SessionLanes}), e só
 * se houver alguém inscrito.
 */
@Component
class DashboardEventListener {

  private final DashboardUpdates updates;
  private final DashboardPublisher publisher;
  private final SessionLanes lanes;

  DashboardEventListener(
      DashboardUpdates updates, DashboardPublisher publisher, SessionLanes lanes) {
    this.updates = updates;
    this.publisher = publisher;
    this.lanes = lanes;
  }

  @EventListener
  void on(IngressoSolicitado event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.participant(
                ParticipantChange.REQUESTED,
                ParticipationStatus.PENDING,
                event.participationId(),
                event.connectionId(),
                event.participantId(),
                event.requestedAt()));
  }

  @EventListener
  void on(ParticipanteAprovado event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.participant(
                ParticipantChange.APPROVED,
                ParticipationStatus.APPROVED,
                event.participationId(),
                event.connectionId(),
                event.participantId(),
                event.approvedAt()));
  }

  /** Fora da lista da issue (Q-02). */
  @EventListener
  void on(ParticipanteRecusado event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.participant(
                ParticipantChange.REJECTED,
                ParticipationStatus.REJECTED,
                event.participationId(),
                event.connectionId(),
                event.participantId(),
                event.rejectedAt()));
  }

  /** A participação continua aprovada; desconectado é estado da conexão (Q-01, CT-059). */
  @EventListener
  void on(ParticipanteDesconectado event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.participant(
                ParticipantChange.DISCONNECTED,
                ParticipationStatus.APPROVED,
                event.participationId(),
                event.connectionId(),
                event.participantId(),
                event.disconnectedAt()));
  }

  @EventListener
  void on(ParticipanteReconectado event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.participant(
                ParticipantChange.CONNECTED,
                ParticipationStatus.APPROVED,
                event.participationId(),
                event.connectionId(),
                event.participantId(),
                event.reconnectedAt()));
  }

  /** Saída voluntária confirmada (PT-PD-05, 0312-Q9). */
  @EventListener
  void on(ParticipanteSaiu event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.participant(
                ParticipantChange.LEFT,
                ParticipationStatus.ENDED,
                event.participationId(),
                event.connectionId(),
                event.participantId(),
                event.leftAt()));
  }

  @EventListener
  void on(ParticipanteRetirado event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.participant(
                ParticipantChange.REMOVED,
                ParticipationStatus.ENDED,
                event.participationId(),
                event.connectionId(),
                event.participantId(),
                event.removedAt()));
  }

  /**
   * Troca de computador pedida: a participação continua aprovada e a conexão nova aguarda o
   * professor (T54; SPEC-018, Q-01 e P-04).
   */
  @EventListener
  void on(TrocaDeComputadorSolicitada event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.participant(
                ParticipantChange.REQUESTED,
                ParticipationStatus.APPROVED,
                event.participationId(),
                event.connectionId(),
                event.participantId(),
                event.requestedAt()));
  }

  /** Troca de computador autorizada: a conexão nova passa a ser a ativa (T54; Q-01 e P-04). */
  @EventListener
  void on(TrocaDeComputadorAutorizada event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.participant(
                ParticipantChange.CONNECTED,
                ParticipationStatus.APPROVED,
                event.participationId(),
                event.connectionId(),
                event.participantId(),
                event.authorizedAt()));
  }

  @EventListener
  void on(AlertaGerado event) {
    dispatch(event.sessionId(), () -> updates.event(event.eventId()));
  }

  @EventListener
  void on(RegistroGravado event) {
    dispatch(event.sessionId(), () -> updates.event(event.eventId()));
  }

  @EventListener
  void on(AlertaAnalisado event) {
    dispatch(event.sessionId(), () -> updates.event(event.eventId()));
  }

  /** Fora da lista da issue (Q-02). */
  @EventListener
  void on(SessaoIniciada event) {
    dispatch(
        event.sessionId(),
        () -> updates.session(SessionChange.STARTED, event.sessionId(), event.startedAt()));
  }

  @EventListener
  void on(HorarioLimiteAlterado event) {
    dispatch(
        event.sessionId(),
        () ->
            updates.session(SessionChange.DEADLINE_CHANGED, event.sessionId(), event.changedAt()));
  }

  @EventListener
  void on(CodigoRegenerado event) {
    dispatch(
        event.sessionId(),
        () -> updates.session(SessionChange.CODE_CHANGED, event.sessionId(), event.generatedAt()));
  }

  @EventListener
  void on(SessaoEncerrada event) {
    dispatch(
        event.sessionId(),
        () -> updates.session(SessionChange.ENDED, event.sessionId(), event.endedAt()));
  }

  /** Pedido registrado, ainda {@code pending} (SPEC-022, seção 7.8, Q-10). */
  @EventListener
  void on(RelatorioSolicitado event) {
    dispatch(
        event.sessionId(),
        () ->
            Optional.of(
                new ReportUpdate(
                    event.reportId(),
                    event.sessionId(),
                    event.participationId(),
                    reportType(event.type()),
                    ReportStatus.PENDING,
                    event.requestedAt())));
  }

  /** Estado aplicado pelo consumo de {@code api.relatorios.concluidos} (SPEC-022, Q-10). */
  @EventListener
  void on(RelatorioAtualizado event) {
    dispatch(
        event.sessionId(),
        () ->
            Optional.of(
                new ReportUpdate(
                    event.reportId(),
                    event.sessionId(),
                    event.participationId(),
                    reportType(event.type()),
                    switch (event.status()) {
                      case processing -> ReportStatus.PROCESSING;
                      case ready -> ReportStatus.READY;
                      case failed -> ReportStatus.FAILED;
                    },
                    event.occurredAt())));
  }

  private static ReportType reportType(RelatorioSolicitado.Type type) {
    return type == RelatorioSolicitado.Type.general ? ReportType.GENERAL : ReportType.INDIVIDUAL;
  }

  private void dispatch(UUID sessionId, Supplier<Optional<DashboardUpdate>> build) {
    Runnable send =
        () ->
            lanes.submit(
                sessionId,
                () -> {
                  if (publisher.hasSubscribers(sessionId)) {
                    build.get().ifPresent(update -> publisher.publish(sessionId, update));
                  }
                });
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              send.run();
            }
          });
    } else {
      send.run();
    }
  }
}
