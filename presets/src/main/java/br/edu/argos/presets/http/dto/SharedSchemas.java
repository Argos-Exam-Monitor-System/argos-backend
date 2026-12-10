package br.edu.argos.presets.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Tipos do contrato v1 que as rotas de presets compartilham com áreas que ainda estão no pacote de
 * exemplo da T05 (SPEC-006, seção 7.2). Os nomes e as anotações são iguais aos de {@code
 * br.edu.argos.contract.common}, então o schema publicado é o mesmo. Uma mudança em um precisa ser
 * repetida no outro até a área restante sair do exemplo.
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

  /** Formato das características de reconhecimento; a resposta copia o JSON do catálogo. */
  @Schema(
      description =
          "Características de reconhecimento de um item de blacklist (RF-07, RF-26, RF-27)."
              + " Proposta; o formato definitivo é da T12. Itens livres usam o mesmo formato.")
  public record RecognitionRules(
      @JsonProperty("process_names")
          @ArraySchema(
              arraySchema = @Schema(description = "Nomes de processo."),
              schema = @Schema(example = "iaexemplo.exe"))
          List<String> processNames,
      @JsonProperty("original_names")
          @ArraySchema(
              arraySchema =
                  @Schema(
                      description = "Nomes originais do executável, que resistem à renomeação."),
              schema = @Schema(example = "iaexemplo.exe"))
          List<String> originalNames,
      @ArraySchema(
              arraySchema = @Schema(description = "Assinantes digitais do executável."),
              schema = @Schema(example = "Fornecedor Exemplo"))
          List<String> signers,
      @JsonProperty("command_line_contains")
          @ArraySchema(
              arraySchema = @Schema(description = "Trechos de linha de comando."),
              schema = @Schema(example = "iaexemplo chat"))
          List<String> commandLineContains,
      @ArraySchema(
              arraySchema = @Schema(description = "Domínios."),
              schema = @Schema(example = "ia.exemplo.invalid"))
          List<String> domains,
      @ArraySchema(
              arraySchema = @Schema(description = "URLs."),
              schema = @Schema(example = "https://ia.exemplo.invalid/chat"))
          List<String> urls,
      @JsonProperty("extension_ids")
          @ArraySchema(
              arraySchema =
                  @Schema(description = "Identificadores de extensão de navegador ou do VS Code."),
              schema = @Schema(example = "publisher.extensao-exemplo"))
          List<String> extensionIds,
      @JsonProperty("window_titles")
          @ArraySchema(
              arraySchema = @Schema(description = "Títulos de janela."),
              schema = @Schema(example = "IA Exemplo"))
          List<String> windowTitles) {

    public RecognitionRules {
      processNames =
          processNames == null ? null : Collections.unmodifiableList(new ArrayList<>(processNames));
      originalNames =
          originalNames == null
              ? null
              : Collections.unmodifiableList(new ArrayList<>(originalNames));
      signers = signers == null ? null : Collections.unmodifiableList(new ArrayList<>(signers));
      commandLineContains =
          commandLineContains == null
              ? null
              : Collections.unmodifiableList(new ArrayList<>(commandLineContains));
      domains = domains == null ? null : Collections.unmodifiableList(new ArrayList<>(domains));
      urls = urls == null ? null : Collections.unmodifiableList(new ArrayList<>(urls));
      extensionIds =
          extensionIds == null ? null : Collections.unmodifiableList(new ArrayList<>(extensionIds));
      windowTitles =
          windowTitles == null ? null : Collections.unmodifiableList(new ArrayList<>(windowTitles));
    }
  }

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
