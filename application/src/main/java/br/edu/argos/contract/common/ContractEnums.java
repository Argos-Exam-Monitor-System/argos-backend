package br.edu.argos.contract.common;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Enums do contrato v1 (SPEC-006, seção 7.3). Os nomes das constantes são os próprios valores
 * publicados no JSON e aceitos nos filtros, por isso estão em minúsculas.
 */
public final class ContractEnums {

  private ContractEnums() {}

  /** DER: status_sessao_avaliacao. */
  @Schema(enumAsRef = true, description = "Estado da sessão.")
  public enum SessionStatus {
    created,
    in_progress,
    finished
  }

  /** DER: tipo_encerramento_sessao. */
  @Schema(enumAsRef = true, description = "Quem encerrou a sessão.")
  public enum ClosureType {
    teacher,
    deadline
  }

  /** DER: tipo_status_participacao. */
  @Schema(enumAsRef = true, description = "Estado da participação.")
  public enum ParticipationStatus {
    pending,
    approved,
    rejected,
    ended
  }

  /** DER: tipo_status_conexao. */
  @Schema(enumAsRef = true, description = "Estado da conexão de um computador.")
  public enum ConnectionStatus {
    online,
    offline,
    closed
  }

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

  /** DER: tipo_origem_evento. */
  @Schema(enumAsRef = true, description = "Quem gerou o evento.")
  public enum EventOrigin {
    client,
    server
  }

  /** DER: status_evidencia. */
  @Schema(enumAsRef = true, description = "Estado da evidência (RNF-23).")
  public enum EvidenceStatus {
    pending,
    received,
    received_late,
    inconsistent,
    not_received
  }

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

  /** DER: tipo_autor_preset. */
  @Schema(enumAsRef = true, description = "Tipo de autor do preset.")
  public enum PresetAuthorType {
    system,
    teacher
  }

  /** DER: categoria_item_blacklist. */
  @Schema(enumAsRef = true, description = "Categoria do item de blacklist.")
  public enum BlacklistCategory {
    program,
    site,
    extension,
    general_signal
  }

  /** DER: tipo_item_livre. */
  @Schema(enumAsRef = true, description = "Tipo do item livre de um preset.")
  public enum FreeItemType {
    program,
    domain_url
  }
}
