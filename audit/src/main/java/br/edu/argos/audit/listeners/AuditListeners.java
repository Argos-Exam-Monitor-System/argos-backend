package br.edu.argos.audit.listeners;

import br.edu.argos.audit.persistence.AuditRepository;
import br.edu.argos.audit.persistence.entities.Auditoria;
import br.edu.argos.participation.api.IngressoSolicitado;
import br.edu.argos.participation.api.ParticipanteAprovado;
import br.edu.argos.participation.api.ParticipanteRecusado;
import br.edu.argos.participation.api.ParticipanteRetirado;
import br.edu.argos.participation.api.ParticipanteSaiu;
import br.edu.argos.reports.api.RelatorioSolicitado;
import br.edu.argos.sessions.api.SessaoCriada;
import br.edu.argos.sessions.api.SessaoEncerrada;
import br.edu.argos.sessions.api.SessionClosure;
import java.util.Map;
import java.util.UUID;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** AFTER_COMMIT, assíncrono, REQUIRES_NEW; nunca consulta a identidade da thread HTTP. */
@Component
class AuditListeners {
  private final AuditRepository store;

  AuditListeners(AuditRepository store) {
    this.store = store;
  }

  @ApplicationModuleListener
  void on(IngressoSolicitado e) {
    store.append(
        Auditoria.forAction(
            id(e.eventId()),
            e.participantId(),
            e.sessionId(),
            "participation.requested",
            "participation",
            e.participationId(),
            Map.of(
                "connection_id",
                e.connectionId(),
                "late_entry",
                e.lateEntry(),
                "reopened",
                e.reopened()),
            e.requestedAt()));
  }

  @ApplicationModuleListener
  void on(ParticipanteAprovado e) {
    store.append(
        Auditoria.forAction(
            id(e.eventId()),
            e.approvedBy(),
            e.sessionId(),
            "participation.approved",
            "participation",
            e.participationId(),
            Map.of("connection_id", e.connectionId(), "late_entry", e.lateEntry()),
            e.approvedAt()));
  }

  @ApplicationModuleListener
  void on(ParticipanteRecusado e) {
    store.append(
        Auditoria.forAction(
            id(e.eventId()),
            e.rejectedBy(),
            e.sessionId(),
            "participation.rejected",
            "participation",
            e.participationId(),
            Map.of("connection_id", e.connectionId()),
            e.rejectedAt()));
  }

  @ApplicationModuleListener
  void on(ParticipanteSaiu e) {
    store.append(
        Auditoria.forAction(
            id(e.eventId()),
            e.participantId(),
            e.sessionId(),
            "participation.left",
            "participation",
            e.participationId(),
            Map.of("connection_id", e.connectionId()),
            e.leftAt()));
  }

  @ApplicationModuleListener
  void on(SessaoCriada e) {
    store.append(
        Auditoria.forAction(
            e.eventId(),
            e.createdBy(),
            e.sessionId(),
            "session.created",
            "session",
            e.sessionId(),
            Map.of(),
            e.createdAt()));
  }

  @ApplicationModuleListener
  void on(ParticipanteRetirado e) {
    store.append(
        Auditoria.forAction(
            e.eventId(),
            e.removedBy(),
            e.sessionId(),
            "participation.removed",
            "participation",
            e.participationId(),
            Map.of("connection_id", e.connectionId()),
            e.removedAt()));
  }

  @ApplicationModuleListener
  void on(SessaoEncerrada e) {
    store.append(
        Auditoria.forAction(
            id(e.eventId()),
            e.endedBy(),
            e.sessionId(),
            "session.ended",
            "session",
            e.sessionId(),
            Map.of("closure", e.closure() == SessionClosure.DEADLINE ? "deadline" : "teacher"),
            e.endedAt()));
  }

  @ApplicationModuleListener
  void on(RelatorioSolicitado e) {
    var details = new java.util.HashMap<String, Object>();
    details.put("type", e.type().name());
    if (e.participationId() != null) {
      details.put("participation_id", e.participationId());
    }
    store.append(
        Auditoria.forAction(
            e.reportId(),
            e.requestedBy(),
            e.sessionId(),
            "report.requested",
            "report",
            e.reportId(),
            details,
            e.requestedAt()));
  }

  /** Eventos legados sem identidade não podem ser deduplicados com segurança. */
  private static UUID id(UUID eventId) {
    return eventId == null ? UUID.randomUUID() : eventId;
  }
}
