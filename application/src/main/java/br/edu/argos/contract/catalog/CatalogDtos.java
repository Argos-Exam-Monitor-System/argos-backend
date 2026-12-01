package br.edu.argos.contract.catalog;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.CommonDtos.RecognitionRules;
import br.edu.argos.contract.common.ContractEnums.BlacklistCategory;
import br.edu.argos.contract.common.ExampleValues;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** DTOs do catálogo de itens de blacklist (T12). */
public final class CatalogDtos {

  private CatalogDtos() {}

  @Schema(description = "Item do catálogo com as características de reconhecimento (RF-07).")
  public record CatalogItem(
      @Schema(
              description = "Id do item.",
              example = ExampleValues.CATALOG_ITEM_ID,
              requiredMode = REQUIRED)
          UUID id,
      @Schema(description = "Nome.", example = "Programa de IA Exemplo", requiredMode = REQUIRED)
          String name,
      @Schema(description = "Categoria.", example = "program", requiredMode = REQUIRED)
          BlacklistCategory category,
      @Schema(requiredMode = REQUIRED) RecognitionRules rules) {}
}
