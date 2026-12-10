package br.edu.argos.presets.persistence;

import br.edu.argos.presets.domain.Preset;
import br.edu.argos.presets.domain.PresetItem;
import br.edu.argos.presets.persistence.entities.ItemPreset;
import br.edu.argos.presets.persistence.entities.PresetBlacklist;
import br.edu.argos.presets.persistence.entities.TipoAutorPreset;
import br.edu.argos.presets.persistence.mappers.PresetEntityMapper;
import br.edu.argos.presets.persistence.repositories.ItemPresetRepository;
import br.edu.argos.presets.persistence.repositories.PresetBlacklistRepository;
import br.edu.argos.presets.ports.PresetFilter;
import br.edu.argos.presets.ports.PresetPage;
import br.edu.argos.presets.ports.PresetStore;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

/**
 * Presets e itens nas tabelas {@code presets_blacklist} e {@code itens_preset}. Um item nunca muda
 * de conteúdo: a edição troca os itens por outros com ids novos, e os que saíram são removidos. O
 * preset em si nunca é removido (PD-08).
 */
@Repository
class JpaPresetStore implements PresetStore {

  /** Por nome sem diferenciar maiúsculas e, no empate, por id (SPEC-030). */
  private static final Sort BY_NAME =
      Sort.by(Sort.Order.asc("nome").ignoreCase(), Sort.Order.asc("id"));

  private static final char LIKE_ESCAPE = '\\';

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
  public PresetPage findAvailable(PresetFilter filter, int page, int size) {
    var result = presets.findAll(matching(filter), PageRequest.of(page, size, BY_NAME));
    var entities = result.getContent();
    var itemsByPreset =
        entities.isEmpty()
            ? Map.<UUID, List<ItemPreset>>of()
            : items
                .findAllByPresetIdIn(entities.stream().map(PresetBlacklist::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(ItemPreset::getPresetId));
    return new PresetPage(
        entities.stream()
            .map(
                entity ->
                    PresetEntityMapper.toDomain(
                        entity, itemsByPreset.getOrDefault(entity.getId(), List.of())))
            .toList(),
        page,
        size,
        result.getTotalElements(),
        result.getTotalPages());
  }

  /**
   * Critérios opcionais (SPEC-030, P-02): só os filtros presentes entram na consulta, sem parâmetro
   * nulo para o PostgreSQL inferir o tipo.
   */
  private static Specification<PresetBlacklist> matching(PresetFilter filter) {
    return (root, query, builder) -> {
      var predicates = new ArrayList<Predicate>();
      predicates.add(builder.isNull(root.get("excluidoEm")));
      if (filter.nameContains() != null) {
        predicates.add(
            builder.like(
                builder.lower(root.<String>get("nome")),
                "%" + escapeLike(filter.nameContains().toLowerCase(Locale.ROOT)) + "%",
                LIKE_ESCAPE));
      }
      if (filter.author() != null) {
        predicates.add(author(filter, root, builder));
      }
      if (filter.catalogItemId() != null) {
        var subquery = query.subquery(UUID.class);
        var item = subquery.from(ItemPreset.class);
        subquery
            .select(item.<UUID>get("presetId"))
            .where(builder.equal(item.get("catalogoItemId"), filter.catalogItemId()));
        predicates.add(root.get("id").in(subquery));
      }
      return builder.and(predicates.toArray(Predicate[]::new));
    };
  }

  private static Predicate author(
      PresetFilter filter, Root<PresetBlacklist> root, CriteriaBuilder builder) {
    var viewer = filter.viewerId();
    return switch (filter.author()) {
      case SYSTEM -> builder.equal(root.get("autorTipo"), TipoAutorPreset.sistema);
      case MINE ->
          viewer == null ? builder.disjunction() : builder.equal(root.get("autorId"), viewer);
      case OTHERS -> {
        var teacher = builder.equal(root.get("autorTipo"), TipoAutorPreset.professor);
        yield viewer == null
            ? teacher
            : builder.and(teacher, builder.notEqual(root.get("autorId"), viewer));
      }
    };
  }

  /** {@code %}, {@code _} e o próprio escape valem como texto no {@code LIKE}. */
  private static String escapeLike(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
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
