package br.edu.argos.reports.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Pedido de relatório e estado da geração (DER: {@code Relatorios}; SPEC-022, seções 7.2 e 7.7).
 *
 * @param requestedBy {@code Usuarios.id} de quem pediu, professor ou coordenador (CT-085)
 * @param participationId só no relatório individual (DER-011)
 */
public record Report(
    UUID id,
    UUID sessionId,
    UUID participationId,
    ReportType type,
    UUID requestedBy,
    Instant requestedAt,
    ReportStatus status,
    Instant processingStartedAt,
    Instant generatedAt,
    PdfFile pdf,
    String error) {

  /** Tamanho de {@code Relatorios.mensagem_erro}. */
  public static final int MAX_ERROR_LENGTH = 500;

  /** Motivo gravado quando o {@code failed} chega sem {@code error} (Q-09). */
  public static final String DEFAULT_ERROR = "Não foi possível gerar o relatório.";

  public Report {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(requestedBy, "requestedBy");
    Objects.requireNonNull(requestedAt, "requestedAt");
    Objects.requireNonNull(status, "status");
    if ((type == ReportType.INDIVIDUAL) != (participationId != null)) {
      throw new IllegalArgumentException("participationId");
    }
  }

  /** Pedido novo, {@code PENDING} (RF-47). */
  public static Report requested(
      UUID id,
      UUID sessionId,
      UUID participationId,
      ReportType type,
      UUID requestedBy,
      Instant requestedAt) {
    return new Report(
        id,
        sessionId,
        participationId,
        type,
        requestedBy,
        requestedAt,
        ReportStatus.PENDING,
        null,
        null,
        null,
        null);
  }

  /**
   * Chave do PDF no bucket de relatórios, a mesma que a reserva exige (SPEC-006, seção 7.11; {@code
   * MQ-RT-22}).
   */
  public String expectedStorageKey() {
    return "relatorios/" + sessionId + "/" + id + ".pdf";
  }

  /**
   * Aplica a mensagem de conclusão (API-R-02; tabela da seção 7.7). Vazio quando a mensagem é
   * repetida ou levaria o estado para trás: ela é ignorada.
   */
  public Optional<Report> apply(ReportCompletion completion, Instant now) {
    if (status.isFinal()) {
      return Optional.empty();
    }
    return switch (completion.outcome()) {
      case PROCESSING ->
          status == ReportStatus.PENDING
              ? Optional.of(with(ReportStatus.PROCESSING, now, null, null, null))
              : Optional.empty();
      case READY ->
          Optional.of(with(ReportStatus.READY, processingStartedAt, now, completion.pdf(), null));
      case FAILED ->
          Optional.of(
              with(
                  ReportStatus.FAILED, processingStartedAt, null, null, error(completion.error())));
    };
  }

  private Report with(
      ReportStatus newStatus, Instant startedAt, Instant generated, PdfFile file, String reason) {
    return new Report(
        id,
        sessionId,
        participationId,
        type,
        requestedBy,
        requestedAt,
        newStatus,
        startedAt,
        generated,
        file,
        reason);
  }

  private static String error(String reason) {
    if (reason == null || reason.isBlank()) {
      return DEFAULT_ERROR;
    }
    var trimmed = reason.strip();
    return trimmed.length() <= MAX_ERROR_LENGTH ? trimmed : trimmed.substring(0, MAX_ERROR_LENGTH);
  }
}
