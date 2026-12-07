package br.edu.argos.reports.http.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Tipos do contrato v1 que as rotas do {@code reports} compartilham com outros módulos (SPEC-006,
 * seção 7.2). Os nomes e as anotações são iguais aos de {@code br.edu.argos.contract.common} e de
 * {@code br.edu.argos.realtime.http.dto.SharedSchemas}, então o schema publicado é o mesmo. Uma
 * mudança em um precisa ser repetida nos outros.
 */
public final class SharedSchemas {

  private SharedSchemas() {}

  /** DER: status_geracao_relatorio. */
  @Schema(enumAsRef = true, description = "Estado da geração do relatório (RF-47).")
  public enum ReportStatus {
    pending,
    processing,
    ready,
    failed
  }

  /** DER: tipo_relatorio. */
  @Schema(enumAsRef = true, description = "Tipo do relatório.")
  public enum ReportType {
    general,
    individual
  }
}
