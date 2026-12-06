package br.edu.argos.sessions.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Tipos do contrato v1 que as rotas da sessão compartilham com áreas que ainda estão no pacote de
 * exemplo da T05 (SPEC-006, seção 7.2), como a coordenação (T28). Os nomes e as anotações são
 * iguais aos de {@code br.edu.argos.contract.common}, então o schema publicado é o mesmo. Uma
 * mudança em um precisa ser repetida no outro até a área restante sair do exemplo.
 */
public final class SharedSchemas {

  private SharedSchemas() {}

  @Schema(description = "Referência a um usuário.")
  public record UserRef(
      @Schema(
              description = "Id do usuário.",
              example = Examples.TEACHER_ID,
              requiredMode = REQUIRED)
          UUID id,
      @Schema(description = "Nome.", example = Examples.TEACHER_NAME, requiredMode = REQUIRED)
          String name) {}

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
}
