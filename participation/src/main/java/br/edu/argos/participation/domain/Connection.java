package br.edu.argos.participation.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Ligação de uma participação a um computador (glossário; DER rev. 3, {@code Conexoes}). A
 * identidade do participante e a do computador são separadas (RN-03).
 *
 * @param windowsUserMismatch usuário do Windows diferente da matrícula do SUAP (RN-05A)
 * @param initialState situação inicial do ambiente em JSON (RF-19)
 * @param swapAuthorizedBy professor que autorizou a troca de computador (T54)
 */
public record Connection(
    UUID id,
    UUID participationId,
    UUID computerId,
    String os,
    String windowsUser,
    boolean windowsUserMismatch,
    String initialState,
    ConnectionStatus status,
    UUID swapAuthorizedBy,
    Instant joinedAt,
    Instant lastSeenAt,
    long lastSequence,
    Instant endedAt) {

  public Connection {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(computerId, "computerId");
    Objects.requireNonNull(os, "os");
    Objects.requireNonNull(windowsUser, "windowsUser");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(joinedAt, "joinedAt");
  }

  /**
   * Conexão do pedido de ingresso: nasce {@code online}, vista no instante do pedido e sem eventos
   * (SPEC-013, Q-07). A T15 passa para {@code offline} sem heartbeat.
   */
  public static Connection open(
      UUID participationId,
      UUID computerId,
      EnvironmentReport report,
      boolean windowsUserMismatch,
      Instant now) {
    return new Connection(
        UUID.randomUUID(),
        participationId,
        computerId,
        report.os(),
        report.windowsUser(),
        windowsUserMismatch,
        report.initialState(),
        ConnectionStatus.ONLINE,
        null,
        now,
        now,
        0,
        null);
  }

  /** Repetição do pedido no mesmo computador: dados novos na mesma conexão (SPEC-013, Q-06). */
  public Connection refresh(EnvironmentReport report, boolean windowsUserMismatch, Instant now) {
    return new Connection(
        id,
        participationId,
        computerId,
        report.os(),
        report.windowsUser(),
        windowsUserMismatch,
        report.initialState(),
        ConnectionStatus.ONLINE,
        swapAuthorizedBy,
        joinedAt,
        now,
        lastSequence,
        endedAt);
  }

  /** Encerramento na recusa, na saída, na troca antes da aprovação ou no fim da sessão. */
  public Connection close(Instant at) {
    if (!isOpen()) {
      return this;
    }
    return new Connection(
        id,
        participationId,
        computerId,
        os,
        windowsUser,
        windowsUserMismatch,
        initialState,
        ConnectionStatus.CLOSED,
        swapAuthorizedBy,
        joinedAt,
        lastSeenAt,
        lastSequence,
        at);
  }

  /**
   * Heartbeat recebido (SPEC-014, seção 7.2): visto agora e, se estava desconectada, de volta a
   * {@code online}. Conexão encerrada não muda.
   */
  public Connection seen(Instant now) {
    if (!isOpen()) {
      return this;
    }
    return new Connection(
        id,
        participationId,
        computerId,
        os,
        windowsUser,
        windowsUserMismatch,
        initialState,
        ConnectionStatus.ONLINE,
        swapAuthorizedBy,
        joinedAt,
        now,
        lastSequence,
        endedAt);
  }

  /**
   * Última sequência informada no heartbeat (SPEC-015, seção 7.9, Q-10). Guarda o valor informado,
   * mesmo menor: o recuo é sinalizado uma vez, no heartbeat que o trouxe, e os seguintes comparam
   * com o novo valor. Conexão encerrada não muda.
   */
  public Connection reportSequence(long reported) {
    if (!isOpen() || reported == lastSequence) {
      return this;
    }
    return new Connection(
        id,
        participationId,
        computerId,
        os,
        windowsUser,
        windowsUserMismatch,
        initialState,
        status,
        swapAuthorizedBy,
        joinedAt,
        lastSeenAt,
        reported,
        endedAt);
  }

  /** O cliente informou uma última sequência menor que a guardada (CT-097; SPEC-015, Q-10). */
  public boolean regressesTo(long reported) {
    return isOpen() && reported < lastSequence;
  }

  /** Sem heartbeat por mais de 15 s (RNF-31; SPEC-014, seção 7.6). */
  public Connection disconnect() {
    if (!isOpen()) {
      return this;
    }
    return new Connection(
        id,
        participationId,
        computerId,
        os,
        windowsUser,
        windowsUserMismatch,
        initialState,
        ConnectionStatus.OFFLINE,
        swapAuthorizedBy,
        joinedAt,
        lastSeenAt,
        lastSequence,
        endedAt);
  }

  /**
   * Autorização da troca de computador pelo professor (API-Q-04, RN-22; SPEC-028, seção 7.5): a
   * conexão passa a ser a ativa da participação. O estado {@code online}/{@code offline} não muda.
   */
  public Connection authorizeSwap(UUID teacherId) {
    Objects.requireNonNull(teacherId, "teacherId");
    if (!isOpen()) {
      throw new IllegalStateException("Conexão encerrada não é autorizada.");
    }
    return new Connection(
        id,
        participationId,
        computerId,
        os,
        windowsUser,
        windowsUserMismatch,
        initialState,
        status,
        teacherId,
        joinedAt,
        lastSeenAt,
        lastSequence,
        endedAt);
  }

  /**
   * Volta ao mesmo computador com o usuário do Windows agora divergente (SPEC-028, seção 7.3,
   * Q-01): só o usuário e a marca mudam; a situação inicial é a do ingresso.
   */
  public Connection markWindowsUserMismatch(String reportedWindowsUser) {
    Objects.requireNonNull(reportedWindowsUser, "reportedWindowsUser");
    return new Connection(
        id,
        participationId,
        computerId,
        os,
        reportedWindowsUser,
        true,
        initialState,
        status,
        swapAuthorizedBy,
        joinedAt,
        lastSeenAt,
        lastSequence,
        endedAt);
  }

  /** Último sinal de vida: o heartbeat mais recente ou, sem nenhum, o pedido de ingresso. */
  public Instant lastSignalAt() {
    return lastSeenAt == null ? joinedAt : lastSeenAt;
  }

  /**
   * A conexão dá sinal: aberta e com o último sinal há no máximo 15 s (RNF-31; SPEC-028, seção 7.7,
   * Q-06). Diferente da presença da T15, não conta do início nem da aprovação.
   */
  public boolean givesSignal(Instant now) {
    return isOpen() && !Presence.isLost(lastSignalAt(), now);
  }

  public boolean isOnline() {
    return isOpen() && status == ConnectionStatus.ONLINE;
  }

  public boolean isOffline() {
    return isOpen() && status == ConnectionStatus.OFFLINE;
  }

  public boolean isOpen() {
    return endedAt == null;
  }
}
