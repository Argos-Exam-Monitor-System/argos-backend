package br.edu.argos.reports.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Pedido confirmado, ainda sem PDF. Nome: issue #22 (T27). Campos: contrato de {@code
 * api.relatorios.gerar}; o produtor deverá publicá-lo na transação que grava o pedido. {@code
 * requestedBy} é Usuarios.id, capturado da identidade autenticada na origem. Cada novo pedido tem
 * reportId próprio; a reentrega mantém esse id e requestedAt. A T52 só consome o evento;
 * publicação/externalização são da T27.
 */
public record RelatorioSolicitado(
    UUID reportId,
    UUID sessionId,
    UUID participationId,
    Type type,
    UUID requestedBy,
    Instant requestedAt) {
  /** Valores do contrato HTTP/AMQP vigente. */
  public enum Type {
    general,
    individual
  }

  public RelatorioSolicitado {
    Objects.requireNonNull(reportId, "reportId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(requestedBy, "requestedBy");
    Objects.requireNonNull(requestedAt, "requestedAt");
    if (type == Type.individual) {
      Objects.requireNonNull(participationId, "participationId");
    }
  }
}
