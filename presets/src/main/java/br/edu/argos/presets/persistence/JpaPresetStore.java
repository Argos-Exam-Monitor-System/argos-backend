package br.edu.argos.presets.persistence;

import br.edu.argos.presets.domain.Preset;
import br.edu.argos.presets.domain.PresetItem;
import br.edu.argos.presets.persistence.entities.ItemPreset;
import br.edu.argos.presets.persistence.entities.PresetBlacklist;
import br.edu.argos.presets.persistence.mappers.PresetEntityMapper;
import br.edu.argos.presets.persistence.repositories.ItemPresetRepository;
import br.edu.argos.presets.persistence.repositories.PresetBlacklistRepository;
import br.edu.argos.presets.ports.PresetStore;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

/**
 * Presets e itens nas tabelas {@code presets_blacklist} e {@code itens_preset}. Um item nunca muda
 * de conteúdo: a edição troca os itens por outros com ids novos, e os que saíram são removidos. O
 * preset em si nunca é removido (PD-08).
 */
@Repository
class JpaPresetStore implements PresetStore {

  private final PresetBlacklistRepository presets;
  private final ItemPresetRepository items;
  private final EntityManager entityManager;

  JpaPresetStore(
      PresetBlacklistRepository presets, ItemPresetRepository items, EntityManager entityManager) {
    this.presets = presets;
    this.items = items;
    this.entityManager = entityManager;
  }

  @Override
  public List<Preset> findAllAvailable() {
    var entities = presets.findAllByExcluidoEmIsNullOrderByNomeAscIdAsc();
    if (entities.isEmpty()) {
      return List.of();
    }
    var itemsByPreset =
        items.findAllByPresetIdIn(entities.stream().map(PresetBlacklist::getId).toList()).stream()
            .collect(Collectors.groupingBy(ItemPreset::getPresetId));
    return entities.stream()
        .map(
            entity ->
                PresetEntityMapper.toDomain(
                    entity, itemsByPreset.getOrDefault(entity.getId(), List.of())))
        .toList();
  }

  @Override
  public Optional<Preset> findAvailable(UUID id) {
    return presets
        .findByIdAndExcluidoEmIsNull(id)
        .map(entity -> PresetEntityMapper.toDomain(entity, items.findAllByPresetIdIn(List.of(id))));
  }

  @Override
  public void save(Preset preset) {
    presets
        .findById(preset.id())
        .ifPresentOrElse(
            entity -> entity.update(preset.name(), preset.updatedAt(), preset.deletedAt()),
            () -> entityManager.persist(PresetEntityMapper.toEntity(preset)));
    var stored = items.findAllByPresetIdIn(List.of(preset.id()));
    var wanted = preset.items().stream().map(PresetItem::id).collect(Collectors.toSet());
    var storedIds = stored.stream().map(ItemPreset::getId).collect(Collectors.toSet());
    items.deleteAll(stored.stream().filter(item -> !wanted.contains(item.getId())).toList());
    preset.items().stream()
        .filter(item -> !storedIds.contains(item.id()))
        .map(item -> PresetEntityMapper.toEntity(preset.id(), item))
        .forEach(entityManager::persist);
  }
}
