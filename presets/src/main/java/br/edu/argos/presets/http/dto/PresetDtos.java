package br.edu.argos.presets.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.presets.http.dto.SharedSchemas.BlacklistCategory;
import br.edu.argos.presets.http.dto.SharedSchemas.FreeItemType;
import br.edu.argos.presets.http.dto.SharedSchemas.PresetAuthorType;
import br.edu.argos.presets.http.dto.SharedSchemas.UserRef;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** DTOs de presets de blacklist (T12). */
public final class PresetDtos {

  private PresetDtos() {}

  @Schema(description = "Preset de blacklist, compartilhado entre professores (RF-09, RN-20).")
  public record Preset(
      @Schema(description = "Id do preset.", example = Examples.PRESET_ID, requiredMode = REQUIRED)
          UUID id,
      @Schema(description = "Nome.", example = "Programação sem IA", requiredMode = REQUIRED)
          String name,
      @JsonProperty("author_type")
          @Schema(description = "Tipo de autor.", example = "teacher", requiredMode = REQUIRED)
          PresetAuthorType authorType,
      @Schema(description = "Autor; ausente nos presets do sistema.") UserRef author,
      @JsonProperty("origin_preset_id")
          @Schema(
              description = "Preset de origem, quando é cópia de outro autor (RN-20).",
              example = Examples.PRESET_ID)
          UUID originPresetId,
      @Schema(requiredMode = REQUIRED) List<PresetItem> items,
      @JsonProperty("created_at") @Schema(example = Examples.CREATED_AT, requiredMode = REQUIRED)
          Instant createdAt,
      @JsonProperty("updated_at") @Schema(example = Examples.UPDATED_AT) Instant updatedAt,
      @Schema(
              description =
                  "O usuário do token é o autor: pode editar sem criar cópia e excluir (SPEC-030).",
              example = "true",
              requiredMode = REQUIRED)
          boolean owned) {

    public Preset {
      items = items == null ? null : Collections.unmodifiableList(new ArrayList<>(items));
    }
  }

  /** Autoria pedida na lista de presets (SPEC-030, P-02). */
  @Schema(
      enumAsRef = true,
      description =
          "Autoria: `mine` (do usuário do token), `system` (do sistema) ou `others` (de outros"
              + " professores).")
  public enum PresetAuthorFilter {
    mine,
    system,
    others
  }

  @Schema(description = "Item do preset: item do catálogo ou item livre, exatamente um (DER-010).")
  public record PresetItem(
      @Schema(
              description = "Id do item no preset.",
              example = Examples.PRESET_ITEM_ID,
              requiredMode = REQUIRED)
          UUID id,
      @JsonProperty("catalog_item") CatalogItemRef catalogItem,
      @JsonProperty("free_item") FreeItem freeItem) {}

  @Schema(description = "Referência a um item do catálogo.")
  public record CatalogItemRef(
      @Schema(example = Examples.CATALOG_ITEM_ID, requiredMode = REQUIRED) UUID id,
      @Schema(example = "Programa de IA Exemplo", requiredMode = REQUIRED) String name,
      @Schema(example = "program", requiredMode = REQUIRED) BlacklistCategory category) {}

  @Schema(description = "Item livre: nome de programa ou domínio/URL (RF-08).")
  @FreeItemValue
  public record FreeItem(
      @Schema(description = "Tipo.", example = "domain_url") @NotNull FreeItemType type,
      @Schema(description = "Valor.", example = "ia.exemplo.invalid") @NotBlank @Size(max = 255)
          String value) {}

  @Schema(description = "Dados para criar ou editar um preset.")
  public record PresetRequest(
      @Schema(description = "Nome.", example = "Programação sem IA") @NotBlank @Size(max = 150)
          String name,
      @Schema(description = "Itens; cada um com `catalog_item_id` ou `free_item`.") @NotNull
          List<@Valid PresetItemRequest> items) {

    public PresetRequest {
      // Preserve null para a validação @NotNull e o contrato de erro HTTP existente.
      items = items == null ? null : Collections.unmodifiableList(new ArrayList<>(items));
    }
  }

  @Schema(description = "Item informado: `catalog_item_id` ou `free_item`, exatamente um.")
  @SingleItemTarget
  public record PresetItemRequest(
      @JsonProperty("catalog_item_id") @Schema(example = Examples.CATALOG_ITEM_ID)
          UUID catalogItemId,
      @JsonProperty("free_item") @Valid FreeItem freeItem) {}
}
