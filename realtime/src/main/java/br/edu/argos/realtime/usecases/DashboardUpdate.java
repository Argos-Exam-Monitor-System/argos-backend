package br.edu.argos.realtime.usecases;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Atualização enviada às inscrições do stream de uma sessão (SPEC-018, seção 7.3, Q-01). */
public sealed interface DashboardUpdate {

  /** Mensagem {@code participante}. */
  record ParticipantUpdate(
      ParticipantChange kind,
      UUID participationId,
      UUID connectionId,
      UUID participantId,
      String registration,
      String name,
      ParticipationStatus status,
      Instant occurredAt)
      implements DashboardUpdate {

    public ParticipantUpdate {
      Objects.requireNonNull(kind, "kind");
      Objects.requireNonNull(participationId, "participationId");
      Objects.requireNonNull(participantId, "participantId");
      Objects.requireNonNull(status, "status");
      Objects.requireNonNull(occurredAt, "occurredAt");
    }
  }

  /** Mensagem {@code evento} ou {@code alerta}, conforme o evento conte como alerta. */
  record EventUpdate(EventView event) implements DashboardUpdate {

    public EventUpdate {
      Objects.requireNonNull(event, "event");
    }
  }

  /** Mensagem {@code sessao}. */
  record SessionUpdate(
      SessionChange kind,
      UUID sessionId,
      SessionStatus status,
      Instant deadline,
      Instant occurredAt)
      implements DashboardUpdate {

    public SessionUpdate {
      Objects.requireNonNull(kind, "kind");
      Objects.requireNonNull(sessionId, "sessionId");
      Objects.requireNonNull(status, "status");
      Objects.requireNonNull(deadline, "deadline");
      Objects.requireNonNull(occurredAt, "occurredAt");
    }
  }

  /**
   * Mensagem {@code relatorio}: pedido ({@code PENDING}) e cada mudança de estado aplicada
   * (SPEC-022, seção 7.8, Q-10).
   */
  record ReportUpdate(
      UUID reportId,
      UUID sessionId,
      UUID participationId,
      ReportType type,
      ReportStatus status,
      Instant occurredAt)
      implements DashboardUpdate {

    public ReportUpdate {
      Objects.requireNonNull(reportId, "reportId");
      Objects.requireNonNull(sessionId, "sessionId");
      Objects.requireNonNull(type, "type");
      Objects.requireNonNull(status, "status");
      Objects.requireNonNull(occurredAt, "occurredAt");
    }
  }

  enum ReportType {
    GENERAL,
    INDIVIDUAL
  }

  enum ReportStatus {
    PENDING,
    PROCESSING,
    READY,
    FAILED
  }

  enum ParticipantChange {
    REQUESTED,
    APPROVED,
    REJECTED,
    CONNECTED,
    DISCONNECTED,
    LEFT,
    REMOVED
  }

  enum ParticipationStatus {
    PENDING,
    APPROVED,
    REJECTED,
    ENDED
  }

  enum SessionChange {
    STARTED,
    DEADLINE_CHANGED,
    CODE_CHANGED,
    ENDED
  }

  enum SessionStatus {
    CREATED,
    IN_PROGRESS,
    FINISHED
  }
}
