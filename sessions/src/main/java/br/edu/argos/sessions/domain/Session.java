package br.edu.argos.sessions.domain;

import br.edu.argos.sessions.api.SessionClosure;
import br.edu.argos.sessions.domain.exceptions.SessionConflictException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Sessão de avaliação (RF-11 a RF-15; SPEC-011). Estados: criada, em andamento e finalizada. Cada
 * transição devolve uma nova instância; quem chama grava o resultado.
 *
 * @param teacherId {@code Usuarios.id} do professor responsável
 * @param codeHash SHA-256 do código normalizado (PT-PD-18)
 * @param closure quem encerrou; {@code null} enquanto não finalizada
 */
public record Session(
    UUID id,
    UUID teacherId,
    UUID presetId,
    String title,
    String classGroup,
    String description,
    SessionStatus status,
    Instant deadline,
    SessionClosure closure,
    String codeHash,
    Instant codeGeneratedAt,
    int blacklistVersion,
    Instant createdAt,
    Instant startedAt,
    Instant endedAt) {

  static final String NOT_CREATED = "A sessão não está no estado created.";
  static final String ALREADY_FINISHED = "A sessão já está finalizada.";
  static final String DEADLINE_PASSED =
      "O horário-limite já passou; altere o horário-limite antes de iniciar.";

  public Session {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(teacherId, "teacherId");
    Objects.requireNonNull(presetId, "presetId");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(deadline, "deadline");
    Objects.requireNonNull(codeHash, "codeHash");
    Objects.requireNonNull(createdAt, "createdAt");
    if ((status == SessionStatus.FINISHED) != (closure != null)) {
      throw new IllegalArgumentException("Só a sessão finalizada tem tipo de encerramento.");
    }
  }

  /** Sessão nova no estado criada, com a versão 1 da blacklist (RF-11). */
  public static Session create(UUID teacherId, SessionDraft draft, String codeHash, Instant now) {
    DeadlinePolicy.require(draft.deadline(), now, now);
    return new Session(
        UUID.randomUUID(),
        teacherId,
        draft.presetId(),
        draft.title(),
        draft.classGroup(),
        draft.description(),
        SessionStatus.CREATED,
        draft.deadline(),
        null,
        codeHash,
        now,
        1,
        now,
        null,
        null);
  }

  public boolean isFinished() {
    return status == SessionStatus.FINISHED;
  }

  /** Ainda não finalizada e com o horário-limite atingido. */
  public boolean isExpired(Instant now) {
    return !isFinished() && !deadline.isAfter(now);
  }

  /** Início pelo professor (RF-13). */
  public Session start(Instant now) {
    if (status != SessionStatus.CREATED) {
      throw new SessionConflictException(NOT_CREATED);
    }
    if (!deadline.isAfter(now)) {
      throw new SessionConflictException(DEADLINE_PASSED);
    }
    return with(SessionStatus.IN_PROGRESS, deadline, null, now, null);
  }

  /** Encerramento pelo professor (RF-15); numa sessão criada, cancela (SPEC-011, Q-06). */
  public Session endByTeacher(Instant now) {
    requireNotFinished();
    return with(SessionStatus.FINISHED, deadline, SessionClosure.TEACHER, startedAt, now);
  }

  /** Encerramento no horário-limite (RF-15, RN-07); o fim registrado é o próprio horário-limite. */
  public Session endAtDeadline(Instant now) {
    if (!isExpired(now)) {
      throw new IllegalStateException("A sessão não está vencida.");
    }
    return with(SessionStatus.FINISHED, deadline, SessionClosure.DEADLINE, startedAt, deadline);
  }

  /** Novo horário-limite (RF-14), no máximo 4 h depois do início (PT-PD-14). */
  public Session changeDeadline(Instant newDeadline, Instant now) {
    requireNotFinished();
    DeadlinePolicy.require(newDeadline, startedAt == null ? now : startedAt, now);
    return with(status, newDeadline, null, startedAt, null);
  }

  /** Novo código; o anterior deixa de valer (RF-12). */
  public Session withNewCode(String newCodeHash, Instant now) {
    requireNotFinished();
    return new Session(
        id,
        teacherId,
        presetId,
        title,
        classGroup,
        description,
        status,
        deadline,
        closure,
        newCodeHash,
        now,
        blacklistVersion,
        createdAt,
        startedAt,
        endedAt);
  }

  /** Troca do preset antes do início, com uma nova versão da blacklist (PT-PD-08). */
  public Session changePreset(UUID newPresetId) {
    if (status != SessionStatus.CREATED) {
      throw new SessionConflictException(NOT_CREATED);
    }
    return new Session(
        id,
        teacherId,
        newPresetId,
        title,
        classGroup,
        description,
        status,
        deadline,
        closure,
        codeHash,
        codeGeneratedAt,
        blacklistVersion + 1,
        createdAt,
        startedAt,
        endedAt);
  }

  private void requireNotFinished() {
    if (isFinished()) {
      throw new SessionConflictException(ALREADY_FINISHED);
    }
  }

  private Session with(
      SessionStatus newStatus,
      Instant newDeadline,
      SessionClosure newClosure,
      Instant newStartedAt,
      Instant newEndedAt) {
    return new Session(
        id,
        teacherId,
        presetId,
        title,
        classGroup,
        description,
        newStatus,
        newDeadline,
        newClosure,
        codeHash,
        codeGeneratedAt,
        blacklistVersion,
        createdAt,
        newStartedAt,
        newEndedAt);
  }
}
