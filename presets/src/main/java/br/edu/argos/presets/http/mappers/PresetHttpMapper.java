package br.edu.argos.presets.http.mappers;

import br.edu.argos.presets.domain.AuthorType;
import br.edu.argos.presets.domain.CatalogCategory;
import br.edu.argos.presets.domain.CatalogItem;
import br.edu.argos.presets.domain.FreeItem;
import br.edu.argos.presets.domain.FreeItemType;
import br.edu.argos.presets.domain.PresetDraft;
import br.edu.argos.presets.domain.PresetItem;
import br.edu.argos.presets.http.dto.CatalogDtos;
import br.edu.argos.presets.http.dto.PresetDtos;
import br.edu.argos.presets.http.dto.SharedSchemas;
import br.edu.argos.presets.http.dto.SharedSchemas.BlacklistCategory;
import br.edu.argos.presets.http.dto.SharedSchemas.PresetAuthorType;
import br.edu.argos.presets.http.dto.SharedSchemas.UserRef;
import br.edu.argos.presets.ports.PresetFilter;
import br.edu.argos.presets.usecases.ListPresetsUseCase;
import br.edu.argos.presets.usecases.PresetDetails;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;

/** Conversão entre o contrato v1 (SPEC-006, seção 7.9) e o domínio de presets. */
public final class PresetHttpMapper {

  private PresetHttpMapper() {}

  public static CatalogDtos.CatalogItem toResponse(CatalogItem item) {
    return new CatalogDtos.CatalogItem(
        item.id(), item.name(), category(item.category()), item.rulesJson());
  }

  /**
   * Preset publicado. Os itens do catálogo vêm primeiro, por categoria e nome, e depois os itens
   * livres, por tipo e valor: a tabela {@code ItensPreset} não guarda posição.
   */
  public static PresetDtos.Preset toResponse(PresetDetails details) {
    var preset = details.preset();
    var catalog = details.catalogItems();
    return new PresetDtos.Preset(
        preset.id(),
        preset.name(),
        preset.authorType() == AuthorType.SYSTEM
            ? PresetAuthorType.system
            : PresetAuthorType.teacher,
        details
            .authorIfPresent()
            .map(author -> new UserRef(author.id(), author.name()))
            .orElse(null),
        preset.originPresetId(),
        preset.items().stream()
            .sorted(itemOrder(catalog))
            .map(item -> toResponse(item, catalog))
            .toList(),
        preset.createdAt(),
        preset.updatedAt(),
        details.owned());
  }

  public static SharedSchemas.Page<PresetDtos.Preset> toPage(ListPresetsUseCase.Result result) {
    return new SharedSchemas.Page<>(
        result.items().stream().map(PresetHttpMapper::toResponse).toList(),
        result.page(),
        result.size(),
        result.totalItems(),
        result.totalPages());
  }

  public static PresetFilter.AuthorFilter toAuthorFilter(PresetDtos.PresetAuthorFilter author) {
    if (author == null) {
      return null;
    }
    return switch (author) {
      case mine -> PresetFilter.AuthorFilter.MINE;
      case system -> PresetFilter.AuthorFilter.SYSTEM;
      case others -> PresetFilter.AuthorFilter.OTHERS;
    };
  }

  public static PresetDraft toDraft(PresetDtos.PresetRequest request) {
    return new PresetDraft(
        request.name().strip(),
        request.items().stream()
            .map(
                item ->
                    new PresetDraft.ItemDraft(
                        item.catalogItemId(),
                        item.freeItem() == null
                            ? null
                            : new FreeItem(
                                freeItemType(item.freeItem().type()),
                                item.freeItem().value().strip())))
            .toList());
  }

  private static PresetDtos.PresetItem toResponse(PresetItem item, Map<UUID, CatalogItem> catalog) {
    if (item.catalogItemId() != null) {
      var catalogItem = catalog.get(item.catalogItemId());
      return new PresetDtos.PresetItem(
          item.id(),
          new PresetDtos.CatalogItemRef(
              catalogItem.id(), catalogItem.name(), category(catalogItem.category())),
          null);
    }
    var free = item.freeItem();
    return new PresetDtos.PresetItem(
        item.id(),
        null,
        new PresetDtos.FreeItem(
            free.type() == FreeItemType.PROGRAM
                ? SharedSchemas.FreeItemType.program
                : SharedSchemas.FreeItemType.domain_url,
            free.value()));
  }

  private static Comparator<PresetItem> itemOrder(Map<UUID, CatalogItem> catalog) {
    return Comparator.comparing((PresetItem item) -> item.catalogItemId() == null)
        .thenComparing(item -> sortKey(item, catalog));
  }

  private static String sortKey(PresetItem item, Map<UUID, CatalogItem> catalog) {
    if (item.catalogItemId() != null) {
      var catalogItem = catalog.get(item.catalogItemId());
      return catalogItem.category().ordinal() + "|" + catalogItem.name() + "|" + item.id();
    }
    return item.freeItem().type().ordinal() + "|" + item.freeItem().value() + "|" + item.id();
  }

  private static BlacklistCategory category(CatalogCategory category) {
    return switch (category) {
      case PROGRAM -> BlacklistCategory.program;
      case SITE -> BlacklistCategory.site;
      case EXTENSION -> BlacklistCategory.extension;
      case GENERAL_SIGNAL -> BlacklistCategory.general_signal;
    };
  }

  private static FreeItemType freeItemType(SharedSchemas.FreeItemType type) {
    return switch (type) {
      case program -> FreeItemType.PROGRAM;
      case domain_url -> FreeItemType.DOMAIN_URL;
    };
  }
}
