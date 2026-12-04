package br.edu.argos.presets.usecases;

import br.edu.argos.presets.api.BlacklistEntry;
import br.edu.argos.presets.api.JsonText;
import br.edu.argos.presets.api.PresetBlacklistSource;
import br.edu.argos.presets.domain.CatalogCategory;
import br.edu.argos.presets.domain.CatalogItem;
import br.edu.argos.presets.domain.FreeItem;
import br.edu.argos.presets.domain.FreeItemType;
import br.edu.argos.presets.domain.PresetItem;
import br.edu.argos.presets.ports.CatalogStore;
import br.edu.argos.presets.ports.PresetStore;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Itens de preset e sinais gerais no formato da blacklist da sessão (SPEC-011, seção 7.6). Um item
 * livre vira regra do mesmo formato do catálogo: o programa, {@code process_names}; o domínio,
 * {@code domains}; a URL ou o domínio com caminho, {@code urls}.
 */
@Service
class PresetBlacklistService implements PresetBlacklistSource {

  private static final Comparator<CatalogItem> CATALOG_ORDER =
      Comparator.comparing(CatalogItem::category).thenComparing(CatalogItem::name);
  private static final Comparator<PresetItem> FREE_ORDER =
      Comparator.comparing((PresetItem item) -> item.freeItem().type())
          .thenComparing(item -> item.freeItem().value());

  private final PresetStore presets;
  private final CatalogStore catalog;

  PresetBlacklistService(PresetStore presets, CatalogStore catalog) {
    this.presets = presets;
    this.catalog = catalog;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<List<BlacklistEntry>> findUsablePresetItems(UUID presetId) {
    return presets.findAvailable(presetId).map(preset -> entries(preset.items()));
  }

  @Override
  @Transactional(readOnly = true)
  public List<BlacklistEntry> generalSignals() {
    return catalog.findAllActive().stream()
        .filter(item -> item.category() == CatalogCategory.GENERAL_SIGNAL)
        .sorted(Comparator.comparing(CatalogItem::name))
        .map(PresetBlacklistService::entry)
        .toList();
  }

  private List<BlacklistEntry> entries(List<PresetItem> items) {
    var active =
        catalog.findActiveByIds(
            items.stream().map(PresetItem::catalogItemId).filter(Objects::nonNull).toList());
    var fromCatalog =
        items.stream()
            .map(PresetItem::catalogItemId)
            .filter(Objects::nonNull)
            .distinct()
            .map(active::get)
            .filter(Objects::nonNull)
            .sorted(CATALOG_ORDER)
            .map(PresetBlacklistService::entry);
    var free =
        items.stream()
            .filter(item -> item.freeItem() != null)
            .sorted(FREE_ORDER)
            .map(item -> entry(item.id(), item.freeItem()));
    return Stream.concat(fromCatalog, free).toList();
  }

  private static BlacklistEntry entry(CatalogItem item) {
    return new BlacklistEntry(
        item.id(),
        item.name(),
        category(item.category()),
        BlacklistEntry.SOURCE_CATALOG,
        item.rulesJson());
  }

  private static BlacklistEntry entry(UUID itemId, FreeItem item) {
    var value = item.value();
    if (item.type() == FreeItemType.PROGRAM) {
      return new BlacklistEntry(
          itemId, value, "program", BlacklistEntry.SOURCE_FREE, rule("process_names", value));
    }
    var key = value.contains("/") ? "urls" : "domains";
    return new BlacklistEntry(itemId, value, "site", BlacklistEntry.SOURCE_FREE, rule(key, value));
  }

  private static String rule(String key, String value) {
    return "{\"" + key + "\":[" + JsonText.quote(value) + "]}";
  }

  private static String category(CatalogCategory category) {
    return switch (category) {
      case PROGRAM -> "program";
      case SITE -> "site";
      case EXTENSION -> "extension";
      case GENERAL_SIGNAL -> BlacklistEntry.CATEGORY_GENERAL_SIGNAL;
    };
  }
}
