package br.edu.argos.realtime.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Tipos do contrato v1 que as rotas do {@code realtime} compartilham com outros módulos e com áreas
 * que ainda estão no pacote de exemplo da T05 (SPEC-006, seção 7.2). Os nomes e as anotações são
 * iguais aos de {@code br.edu.argos.contract.common}, então o schema publicado é o mesmo. Uma
 * mudança em um precisa ser repetida nos outros.
 */
public final class SharedSchemas {

  private SharedSchemas() {}

  @Schema(
      description =
          "Página de resultados. Parâmetros `page` (a partir de 0) e `size` (padrão 50, máximo"
              + " 200). Proposta.")
  public record Page<T>(
      @Schema(requiredMode = REQUIRED) List<T> items,
      @Schema(description = "Página atual, a partir de 0.", example = "0", requiredMode = REQUIRED)
          int page,
      @Schema(description = "Tamanho da página.", example = "50", requiredMode = REQUIRED) int size,
      @JsonProperty("total_items")
          @Schema(description = "Total de itens.", example = "1", requiredMode = REQUIRED)
          long totalItems,
      @JsonProperty("total_pages")
          @Schema(description = "Total de páginas.", example = "1", requiredMode = REQUIRED)
          int totalPages) {

    public Page {
      items = items == null ? null : Collections.unmodifiableList(new ArrayList<>(items));
    }
  }

  @Schema(description = "Participante identificado pelo SUAP (RF-04).")
  public record ParticipantRef(
      @Schema(
              description = "Id do usuário participante.",
              example = Examples.PARTICIPANT_ID,
              requiredMode = REQUIRED)
          UUID id,
      @Schema(description = "Matrícula.", example = Examples.REGISTRATION, requiredMode = REQUIRED)
          String registration,
      @Schema(description = "Nome.", example = Examples.PARTICIPANT_NAME, requiredMode = REQUIRED)
          String name) {}

  /** DER: status_sessao_avaliacao. */
  @Schema(enumAsRef = true, description = "Estado da sessão.")
  public enum SessionStatus {
    created,
    in_progress,
    finished
  }

  /** DER: tipo_status_participacao. */
  @Schema(enumAsRef = true, description = "Estado da participação.")
  public enum ParticipationStatus {
    pending,
    approved,
    rejected,
    ended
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
}
