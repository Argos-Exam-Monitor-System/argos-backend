package br.edu.argos.reports.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Mensagem de {@code api.relatorios.concluidos} já lida (SPEC-022, seção 7.7): {@code processing},
 * {@code ready} com o PDF ou {@code failed} com o motivo. {@code receipt} é o recibo da reserva de
 * geração, que o Serviço de Relatórios manda no header AMQP {@code receipt} (P-02).
 */
public record ReportCompletion(
    UUID reportId, Outcome outcome, PdfFile pdf, String error, UUID receipt) {

  public enum Outcome {
    PROCESSING,
    READY,
    FAILED
  }

  public ReportCompletion {
    Objects.requireNonNull(reportId, "reportId");
    Objects.requireNonNull(outcome, "outcome");
    if (outcome == Outcome.READY) {
      Objects.requireNonNull(pdf, "pdf");
    }
  }
}
