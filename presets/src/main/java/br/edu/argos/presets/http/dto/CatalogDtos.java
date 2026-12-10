package br.edu.argos.presets.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.presets.http.dto.SharedSchemas.BlacklistCategory;
import br.edu.argos.presets.http.dto.SharedSchemas.RecognitionRules;
import com.fasterxml.jackson.annotation.JsonRawValue;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** DTOs do catálogo de itens de blacklist (T12). */
public final class CatalogDtos {

  private CatalogDtos() {}

  @Schema(description = "Item do catálogo com as características de reconhecimento (RF-07).")
  public record CatalogItem(
      @Schema(
              description = "Id do item.",
              example = Examples.CATALOG_ITEM_ID,
              requiredMode = REQUIRED)
          UUID id,
      @Schema(description = "Nome.", example = "Programa de IA Exemplo", requiredMode = REQUIRED)
          String name,
      @Schema(description = "Categoria.", example = "program", requiredMode = REQUIRED)
          BlacklistCategory category,
      /* O JSON de CatalogoItensBlacklist.regras, já no formato publicado. */
      @JsonRawValue @Schema(implementation = RecognitionRules.class, requiredMode = REQUIRED)
          String rules) {}
}
