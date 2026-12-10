package br.edu.argos.reports.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Mudança de estado aplicada a um relatório pelo consumo de {@code api.relatorios.concluidos}
 * (SPEC-022, seção 7.8, Q-10), publicada na mesma transação. A criação ({@code pending}) é avisada
 * por {@link RelatorioSolicitado}. Mensagem ignorada (repetida ou para trás) não publica nada.
 */
public record RelatorioAtualizado(
    UUID reportId,
    UUID sessionId,
    UUID participationId,
    RelatorioSolicitado.Type type,
    Status status,
    Instant occurredAt) {

  /** Estados alcançados pela conclusão, nos valores do contrato (API-R-02). */
  public enum Status {
    processing,
    ready,
    failed
  }

  public RelatorioAtualizado {
    Objects.requireNonNull(reportId, "reportId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(occurredAt, "occurredAt");
  }
}
