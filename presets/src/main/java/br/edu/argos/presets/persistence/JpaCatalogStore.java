package br.edu.argos.presets.persistence;

import br.edu.argos.presets.domain.CatalogItem;
import br.edu.argos.presets.persistence.entities.CatalogoItemBlacklist;
import br.edu.argos.presets.persistence.mappers.PresetEntityMapper;
import br.edu.argos.presets.persistence.repositories.CatalogoItemBlacklistRepository;
import br.edu.argos.presets.ports.CatalogStore;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
class JpaCatalogStore implements CatalogStore {

  private final CatalogoItemBlacklistRepository catalog;

  JpaCatalogStore(CatalogoItemBlacklistRepository catalog) {
    this.catalog = catalog;
  }

  @Override
  public List<CatalogItem> findAllActive() {
    return catalog.findAllByAtivoTrueOrderByCategoriaAscNomeAsc().stream()
        .map(PresetEntityMapper::toDomain)
        .toList();
  }

  @Override
  public Map<UUID, CatalogItem> findActiveByIds(Collection<UUID> ids) {
    return ids.isEmpty() ? Map.of() : byId(catalog.findAllByIdInAndAtivoTrue(Set.copyOf(ids)));
  }

  @Override
  public Map<UUID, CatalogItem> findByIds(Collection<UUID> ids) {
    return ids.isEmpty() ? Map.of() : byId(catalog.findAllById(Set.copyOf(ids)));
  }

  private static Map<UUID, CatalogItem> byId(List<CatalogoItemBlacklist> entities) {
    return entities.stream()
        .map(PresetEntityMapper::toDomain)
        .collect(Collectors.toUnmodifiableMap(CatalogItem::id, Function.identity()));
  }
}
