package br.edu.argos.contract.common;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

/** Tipos compartilhados pelas áreas do contrato (SPEC-006). */
public final class CommonDtos {

  private CommonDtos() {}

  @Schema(description = "Referência a um usuário.")
  public record UserRef(
      @Schema(
              description = "Id do usuário.",
              example = ExampleValues.TEACHER_ID,
              requiredMode = REQUIRED)
          UUID id,
      @Schema(description = "Nome.", example = ExampleValues.TEACHER_NAME, requiredMode = REQUIRED)
          String name) {}

  @Schema(description = "Participante identificado pelo SUAP (RF-04).")
  public record ParticipantRef(
      @Schema(
              description = "Id do usuário participante.",
              example = ExampleValues.PARTICIPANT_ID,
              requiredMode = REQUIRED)
          UUID id,
      @Schema(
              description = "Matrícula.",
              example = ExampleValues.REGISTRATION,
              requiredMode = REQUIRED)
          String registration,
      @Schema(
              description = "Nome.",
              example = ExampleValues.PARTICIPANT_NAME,
              requiredMode = REQUIRED)
          String name) {}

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
          List<String> windowTitles) {}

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

    public static <T> Page<T> single(T item) {
      return new Page<>(List.of(item), 0, 50, 1, 1);
    }
  }
}
