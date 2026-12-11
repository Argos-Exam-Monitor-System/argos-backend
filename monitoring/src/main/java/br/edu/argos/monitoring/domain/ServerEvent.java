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
 * @param receivedAt {@code recebido_em}: o instante da detecção, ou o recebimento do lote que
 *     revelou o fato (SPEC-015, Q-11)
 */
public record ServerEvent(
    UUID id,
    UUID connectionId,
    String type,
    EventClassification classification,
    String data,
    Instant occurredAt,
    Instant receivedAt) {

  public static final String WINDOWS_USER_MISMATCH = "windows_user_mismatch";
  public static final String PARTICIPANT_LEFT = "participant_left";
  public static final String PARTICIPANT_REMOVED = "participant_removed";
  public static final String PARTICIPANT_DISCONNECTED = "participant_disconnected";
  public static final String PARTICIPANT_RECONNECTED = "participant_reconnected";
  public static final String HMAC_KEY_REISSUED = "hmac_key_reissued";
  public static final String EVENT_CHAIN_BROKEN = "event_chain_broken";
  public static final String CLIENT_RESTARTED_OFFLINE = "client_restarted_offline";
  public static final String COMPUTER_SWITCH_AUTHORIZED = "computer_switch_authorized";
  public static final String SIMULTANEOUS_CONNECTION = "simultaneous_connection";
  public static final String EVIDENCE_INCONSISTENT = "evidence_inconsistent";
  public static final String EVIDENCE_EVENT_MISSING = "evidence_event_missing";

  /** Motivos de {@code event_chain_broken} (SPEC-015, seção 7.9, Q-07). */
  public static final String SEQUENCE_GAP = "sequence_gap";

  public static final String INVALID_HMAC = "invalid_hmac";
  public static final String SEQUENCE_REUSED = "sequence_reused";
  public static final String SEQUENCE_REGRESSED = "sequence_regressed";

  public ServerEvent {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(classification, "classification");
    Objects.requireNonNull(data, "data");
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(receivedAt, "receivedAt");
  }

  /** O evento conta como alerta (RF-35, RN-13). */
  public boolean isAlert() {
    return classification == EventClassification.ALERT;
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
        occurredAt,
        occurredAt);
  }

  /** Retirada pelo professor: registro distinto de saída voluntária (SPEC-029). */
  public static ServerEvent participantRemoved(
      UUID connectionId, UUID removedBy, Instant occurredAt) {
    return new ServerEvent(
        UUID.randomUUID(),
        connectionId,
        PARTICIPANT_REMOVED,
        EventClassification.RECORD,
        "{\"removed_by\":\"" + removedBy + "\"}",
        occurredAt,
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
        occurredAt,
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
        occurredAt,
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
        occurredAt,
        occurredAt);
  }

  /**
   * Troca de computador autorizada pelo professor: registro na conexão nova, com a conexão
   * encerrada pela troca (API-Q-04; SPEC-028, seção 7.5, Q-04). O professor fica em {@code
   * conexoes.troca_autorizada_por_id}.
   */
  public static ServerEvent computerSwitchAuthorized(
      UUID connectionId, UUID previousConnectionId, Instant occurredAt) {
    return new ServerEvent(
        UUID.randomUUID(),
        connectionId,
        COMPUTER_SWITCH_AUTHORIZED,
        EventClassification.RECORD,
        "{\"previous_connection_id\":\"" + previousConnectionId + "\"}",
        occurredAt,
        occurredAt);
  }

  /**
   * O mesmo participante em dois clientes: alerta na conexão que passou a dar sinal, com a outra
   * conexão aberta (RF-34, RN-19; CT-052; SPEC-028, seção 7.7, Q-06).
   */
  public static ServerEvent simultaneousConnection(
      UUID connectionId, UUID otherConnectionId, Instant occurredAt) {
    return new ServerEvent(
        UUID.randomUUID(),
        connectionId,
        SIMULTANEOUS_CONNECTION,
        EventClassification.ALERT,
        "{\"other_connection_id\":\"" + otherConnectionId + "\"}",
        occurredAt,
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
        occurredAt,
        occurredAt);
  }

  /**
   * Lacuna de sequência: as sequências de {@code missingFrom} a {@code missingTo} não chegaram
   * (RNF-21; SPEC-015, P-04). Alerta para análise (RN-17).
   */
  public static ServerEvent sequenceGap(
      UUID connectionId, long missingFrom, long missingTo, Instant detectedAt) {
    return eventChainBroken(
        connectionId,
        "{\"reason\":\""
            + SEQUENCE_GAP
            + "\",\"missing_from\":"
            + missingFrom
            + ",\"missing_to\":"
            + missingTo
            + "}",
        detectedAt);
  }

  /** HMAC que não confere, ou evento assinado sem chave que o cubra (SPEC-015, seção 7.8). */
  public static ServerEvent invalidHmac(
      UUID connectionId, long sequence, UUID eventId, Instant detectedAt) {
    return eventChainBroken(
        connectionId,
        "{\"reason\":\""
            + INVALID_HMAC
            + "\",\"sequence\":"
            + sequence
            + ",\"event_id\":"
            + JsonString.quote(eventId.toString())
            + "}",
        detectedAt);
  }

  /**
   * Outro evento com a mesma sequência na conexão: o novo não é gravado (DER-006; SPEC-015, Q-05).
   */
  public static ServerEvent sequenceReused(
      UUID connectionId, long sequence, UUID storedEventId, UUID rejectedEventId, Instant at) {
    return eventChainBroken(
        connectionId,
        "{\"reason\":\""
            + SEQUENCE_REUSED
            + "\",\"sequence\":"
            + sequence
            + ",\"event_id\":"
            + JsonString.quote(storedEventId.toString())
            + ",\"rejected_event_id\":"
            + JsonString.quote(rejectedEventId.toString())
            + "}",
        at);
  }

  /** O heartbeat informou uma última sequência menor que a anterior (CT-097; SPEC-015, Q-10). */
  public static ServerEvent sequenceRegressed(
      UUID connectionId, long previousLastSequence, long reportedLastSequence, Instant at) {
    return eventChainBroken(
        connectionId,
        "{\"reason\":\""
            + SEQUENCE_REGRESSED
            + "\",\"previous_last_sequence\":"
            + previousLastSequence
            + ",\"reported_last_sequence\":"
            + reportedLastSequence
            + "}",
        at);
  }

  /**
   * Eventos sem HMAC depois de reinício sem rede, com a quantidade (PT-PD-06; SPEC-015, Q-07): um
   * por trecho contínuo de eventos sem assinatura em cada lote. Alerta para análise.
   *
   * @param occurredAt {@code occurred_at} do primeiro evento do trecho
   * @param receivedAt recebimento do lote que trouxe o trecho
   */
  public static ServerEvent clientRestartedOffline(
      UUID connectionId,
      long unsignedEvents,
      long fromSequence,
      long toSequence,
      Instant occurredAt,
      Instant receivedAt) {
    return new ServerEvent(
        UUID.randomUUID(),
        connectionId,
        CLIENT_RESTARTED_OFFLINE,
        EventClassification.ALERT,
        "{\"unsigned_events\":"
            + unsignedEvents
            + ",\"from_sequence\":"
            + fromSequence
            + ",\"to_sequence\":"
            + toSequence
            + "}",
        occurredAt,
        receivedAt);
  }

  private static ServerEvent eventChainBroken(UUID connectionId, String data, Instant detectedAt) {
    return new ServerEvent(
        UUID.randomUUID(),
        connectionId,
        EVENT_CHAIN_BROKEN,
        EventClassification.ALERT,
        data,
        detectedAt,
        detectedAt);
  }
}
