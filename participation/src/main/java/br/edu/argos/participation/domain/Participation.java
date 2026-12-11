package br.edu.argos.participation.domain;

import br.edu.argos.participation.domain.exceptions.ParticipationConflictException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Participação de um participante numa sessão (RF-18 a RF-21; SPEC-013). Uma por participante e
 * sessão (DER-004). Cada transição devolve uma nova instância; quem chama grava o resultado.
 *
 * @param participantId {@code Usuarios.id} do participante
 * @param lateEntry pedido feito com a sessão em andamento (RN-22; SPEC-013, Q-08)
 * @param verifiedBy {@code Usuarios.id} do professor que aprovou ou recusou
 */
public record Participation(
    UUID id,
    UUID sessionId,
    UUID participantId,
    ParticipationStatus status,
    Instant noticeAcceptedAt,
    boolean lateEntry,
    UUID verifiedBy,
    Instant verifiedAt,
    Instant createdAt,
    Instant endedAt) {

  static final String NOT_PENDING = "A participação não está pendente.";
  static final String NOT_APPROVED = "A participação não está aprovada ou já está encerrada.";

  public Participation {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(noticeAcceptedAt, "noticeAcceptedAt");
    Objects.requireNonNull(createdAt, "createdAt");
  }

  /** Primeiro pedido do participante na sessão (CT-024). */
  public static Participation request(
      UUID sessionId,
      UUID participantId,
      Instant noticeAcceptedAt,
      boolean lateEntry,
      Instant now) {
    return new Participation(
        UUID.randomUUID(),
        sessionId,
        participantId,
        ParticipationStatus.PENDING,
        noticeAcceptedAt,
        lateEntry,
        null,
        null,
        now,
        null);
  }

  /**
   * Novo pedido sobre a participação existente (SPEC-013, Q-06). Pendente continua pendente, com o
   * aceite mais recente; recusada ou encerrada volta a pendente na mesma linha (PT-PD-09,
   * PT-PD-05); aprovada continua aprovada, só com o aceite mais recente: é a volta no mesmo
   * computador ou o pedido de troca (API-Q-04; SPEC-028, seção 7.3, Q-02).
   */
  public Participation requestAgain(Instant noticeAcceptedAt, boolean lateEntry) {
    return switch (status) {
      case PENDING ->
          new Participation(
              id,
              sessionId,
              participantId,
              status,
              noticeAcceptedAt,
              lateEntry,
              verifiedBy,
              verifiedAt,
              createdAt,
              endedAt);
      case REJECTED, ENDED ->
          new Participation(
              id,
              sessionId,
              participantId,
              ParticipationStatus.PENDING,
              noticeAcceptedAt,
              lateEntry,
              null,
              null,
              createdAt,
              null);
      case APPROVED ->
          new Participation(
              id,
              sessionId,
              participantId,
              status,
              noticeAcceptedAt,
              this.lateEntry,
              verifiedBy,
              verifiedAt,
              createdAt,
              endedAt);
    };
  }

  /** Aprovação pelo professor (RF-21, RN-22; CT-027, CT-029). */
  public Participation approve(UUID teacherId, Instant now) {
    return verify(ParticipationStatus.APPROVED, teacherId, now);
  }

  /** Recusa pelo professor (RF-21; CT-028). */
  public Participation reject(UUID teacherId, Instant now) {
    return verify(ParticipationStatus.REJECTED, teacherId, now);
  }

  /** Saída voluntária (PT-PD-05; CT-079). */
  public Participation leave(Instant now) {
    return remove(now);
  }

  /** Encerra uma participação aprovada, preservando histórico e possibilidade de novo pedido. */
  public Participation remove(Instant now) {
    if (status != ParticipationStatus.APPROVED) {
      throw new ParticipationConflictException(NOT_APPROVED);
    }
    return end(now);
  }

  /**
   * Fim da sessão (SPEC-013, seção 7.9): pendente e aprovada passam a encerrada; recusada e
   * encerrada ficam como estão.
   */
  public Participation endWithSession(Instant endedAt) {
    return isOpen() ? end(endedAt) : this;
  }

  /** Pendente ou aprovada. */
  public boolean isOpen() {
    return status == ParticipationStatus.PENDING || status == ParticipationStatus.APPROVED;
  }

  private Participation verify(ParticipationStatus next, UUID teacherId, Instant now) {
    Objects.requireNonNull(teacherId, "teacherId");
    if (status != ParticipationStatus.PENDING) {
      throw new ParticipationConflictException(NOT_PENDING);
    }
    return new Participation(
        id,
        sessionId,
        participantId,
        next,
        noticeAcceptedAt,
        lateEntry,
        teacherId,
        now,
        createdAt,
        endedAt);
  }

  private Participation end(Instant at) {
    return new Participation(
        id,
        sessionId,
        participantId,
        ParticipationStatus.ENDED,
        noticeAcceptedAt,
        lateEntry,
        verifiedBy,
        verifiedAt,
        createdAt,
        at);
  }
}
