package br.edu.argos.monitoring.http.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Tipos do contrato v1 que o lote de eventos compartilha com áreas que ainda estão no pacote de
 * exemplo da T05 (SPEC-006, seção 7.2), como a consulta de eventos (T21). O nome e as anotações são
 * iguais aos de {@code br.edu.argos.contract.common.ContractEnums}, então o schema publicado é o
 * mesmo. Uma mudança em um precisa ser repetida no outro até a área restante sair do exemplo.
 */
public final class SharedSchemas {

  private SharedSchemas() {}

  /** DER: tipo_classificacao_evento. */
  @Schema(
      enumAsRef = true,
      description =
          "Classificação do evento. Alerta é ocorrência para análise humana, não conclusão de"
              + " fraude (RN-08, RN-09).")
  public enum EventClassification {
    record,
    alert
  }
}
