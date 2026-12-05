package br.edu.argos.monitoring.domain;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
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
  public static final String PARTICIPANT_DISCONNECTED = "participant_disconnected";
  public static final String PARTICIPANT_RECONNECTED = "participant_reconnected";
  public static final String HMAC_KEY_REISSUED = "hmac_key_reissued";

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

  /**
   * Mais de 15 s sem heartbeat: alerta, para verificação e não como irregularidade (RNF-31, RN-10;
   * SPEC-014, Q-10). {@code occurredAt} é o instante em que o limite foi passado.
   */
  public static ServerEvent participantDisconnected(
      UUID connectionId, Instant lastSeenAt, Instant occurredAt) {
    return new ServerEvent(
        UUID.randomUUID(),
        connectionId,
        PARTICIPANT_DISCONNECTED,
        EventClassification.ALERT,
        "{\"last_seen_at\":"
            + JsonString.quote(DateTimeFormatter.ISO_INSTANT.format(lastSeenAt))
            + "}",
        occurredAt);
  }

  /** O heartbeat voltou: registro, sem dados (PT-PD-01; SPEC-014, Q-10). */
  public static ServerEvent participantReconnected(UUID connectionId, Instant occurredAt) {
    return new ServerEvent(
        UUID.randomUUID(),
        connectionId,
        PARTICIPANT_RECONNECTED,
        EventClassification.RECORD,
        "{}",
        occurredAt);
  }

  /**
   * Chave HMAC nova entregue: registro com a primeira sequência da nova chave (PT-PD-06; SPEC-014,
   * Q-12). O id do evento é o id da entrega, de onde a chave é derivada (P-01); a chave não entra.
   */
  public static ServerEvent hmacKeyReissued(
      UUID deliveryId, UUID connectionId, long fromSequence, Instant occurredAt) {
    return new ServerEvent(
        deliveryId,
        connectionId,
        HMAC_KEY_REISSUED,
        EventClassification.RECORD,
        "{\"from_sequence\":" + fromSequence + "}",
        occurredAt);
  }
}
