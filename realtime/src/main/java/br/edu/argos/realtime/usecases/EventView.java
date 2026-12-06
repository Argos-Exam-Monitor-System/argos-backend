package br.edu.argos.realtime.usecases;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Evento ou alerta da sessão como a dashboard o vê (SPEC-006, seção 7.9; SPEC-018, seção 7.5). Não
 * leva o HMAC. Alerta é ocorrência para análise humana, não conclusão de fraude (RN-08).
 *
 * @param dataJson objeto JSON de {@code dados_evento}
 * @param evidence print do evento; {@code null} sem print (Q-10)
 * @param reviewedBy {@code Usuarios.id} de quem marcou como analisado
 */
public record EventView(
    UUID id,
    UUID participationId,
    UUID connectionId,
    Origin origin,
    Long sequence,
    String type,
    Classification classification,
    String blacklistItem,
    Integer blacklistVersion,
    String dataJson,
    Instant occurredAt,
    Instant receivedAt,
    boolean classificationDivergence,
    Evidence evidence,
    Instant reviewedAt,
    UUID reviewedBy) {

  public EventView {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(origin, "origin");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(classification, "classification");
    Objects.requireNonNull(dataJson, "dataJson");
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(receivedAt, "receivedAt");
  }

  /** Conta como alerta: classificação de alerta ou divergência (015-P-06). */
  public boolean countsAsAlert() {
    return classification == Classification.ALERT || classificationDivergence;
  }

  public enum Origin {
    CLIENT,
    SERVER
  }

  public enum Classification {
    RECORD,
    ALERT
  }

  public enum EvidenceStatus {
    PENDING,
    RECEIVED,
    RECEIVED_LATE,
    INCONSISTENT,
    NOT_RECEIVED
  }

  /** Evidência do evento (SPEC-006, {@code EvidenceRef}). */
  public record Evidence(UUID id, EvidenceStatus status, String sha256) {

    public Evidence {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(status, "status");
      Objects.requireNonNull(sha256, "sha256");
    }
  }
}
