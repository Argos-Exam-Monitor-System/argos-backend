package br.edu.argos.events.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Evento gerado pela API, guardado na tabela de eventos com origem servidor, sem sequência e sem
 * HMAC (PT-PD-01; contrato de eventos e integridade). Não é conclusão de fraude (RN-08).
 *
 * @param type valor do catálogo de {@code type} (API-Q-10)
 * @param data objeto JSON de {@code dados_evento}
 */
public record ServerEvent(
    UUID id,
    UUID connectionId,
    String type,
    EventClassification classification,
    String data,
    Instant occurredAt) {

  public static final String WINDOWS_USER_MISMATCH = "windows_user_mismatch";
  public static final String PARTICIPANT_LEFT = "participant_left";

  public ServerEvent {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(classification, "classification");
    Objects.requireNonNull(data, "data");
    Objects.requireNonNull(occurredAt, "occurredAt");
  }

  /**
   * Usuário do Windows diferente da matrícula do SUAP: alerta (RF-05, RN-05A; SPEC-013, Q-16). A
   * matrícula não entra porque já está na participação.
   */
  public static ServerEvent windowsUserMismatch(
      UUID connectionId, String windowsUser, Instant occurredAt) {
    return new ServerEvent(
        UUID.randomUUID(),
        connectionId,
        WINDOWS_USER_MISMATCH,
        EventClassification.ALERT,
        "{\"windows_user\":" + JsonString.quote(windowsUser) + "}",
        occurredAt);
  }

  /** Saída voluntária: registro, sem dados (PT-PD-05; SPEC-013, Q-16). */
  public static ServerEvent participantLeft(UUID connectionId, Instant occurredAt) {
    return new ServerEvent(
        UUID.randomUUID(),
        connectionId,
        PARTICIPANT_LEFT,
        EventClassification.RECORD,
        "{}",
        occurredAt);
  }
}
