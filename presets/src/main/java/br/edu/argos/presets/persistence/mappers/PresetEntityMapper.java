package br.edu.argos.presets.persistence.mappers;

import br.edu.argos.presets.domain.AuthorType;
import br.edu.argos.presets.domain.CatalogCategory;
import br.edu.argos.presets.domain.CatalogItem;
import br.edu.argos.presets.domain.FreeItem;
import br.edu.argos.presets.domain.FreeItemType;
import br.edu.argos.presets.domain.Preset;
import br.edu.argos.presets.domain.PresetItem;
import br.edu.argos.presets.persistence.entities.CatalogoItemBlacklist;
import br.edu.argos.presets.persistence.entities.CategoriaItemBlacklist;
import br.edu.argos.presets.persistence.entities.ItemPreset;
import br.edu.argos.presets.persistence.entities.PresetBlacklist;
import br.edu.argos.presets.persistence.entities.TipoAutorPreset;
import br.edu.argos.presets.persistence.entities.TipoItemLivre;
import java.util.List;
import java.util.UUID;

/** Conversão entre as entidades do DER rev. 3 e o domínio de presets. */
public final class PresetEntityMapper {

  private PresetEntityMapper() {}

  public static CatalogItem toDomain(CatalogoItemBlacklist entity) {
    return new CatalogItem(
        entity.getId(), entity.getNome(), category(entity.getCategoria()), entity.getRegras());
  }

  public static Preset toDomain(PresetBlacklist entity, List<ItemPreset> items) {
    return new Preset(
        entity.getId(),
        entity.getNome(),
        authorType(entity.getAutorTipo()),
        entity.getAutorId(),
        entity.getOrigemPresetId(),
        items.stream().map(PresetEntityMapper::toDomain).toList(),
        entity.getCriadoEm(),
        entity.getAtualizadoEm(),
        entity.getExcluidoEm());
  }

  public static PresetBlacklist toEntity(Preset preset) {
    return new PresetBlacklist(
        preset.id(),
        preset.name(),
        tipoAutor(preset.authorType()),
        preset.authorId(),
        preset.originPresetId(),
        preset.createdAt(),
        preset.updatedAt(),
        preset.deletedAt());
  }

  public static ItemPreset toEntity(UUID presetId, PresetItem item) {
    var free = item.freeItem();
    return new ItemPreset(
        item.id(),
        presetId,
        item.catalogItemId(),
        free == null ? null : tipoItemLivre(free.type()),
        free == null ? null : free.value());
  }

  private static PresetItem toDomain(ItemPreset entity) {
    var free =
        entity.getTipoItemLivre() == null
            ? null
            : new FreeItem(freeItemType(entity.getTipoItemLivre()), entity.getValorLivre());
    return new PresetItem(entity.getId(), entity.getCatalogoItemId(), free);
  }

  private static CatalogCategory category(CategoriaItemBlacklist categoria) {
    return switch (categoria) {
      case programa -> CatalogCategory.PROGRAM;
      case site -> CatalogCategory.SITE;
      case extensao -> CatalogCategory.EXTENSION;
      case sinal_geral -> CatalogCategory.GENERAL_SIGNAL;
    };
  }

  private static AuthorType authorType(TipoAutorPreset tipo) {
    return switch (tipo) {
      case sistema -> AuthorType.SYSTEM;
      case professor -> AuthorType.TEACHER;
    };
  }

  private static TipoAutorPreset tipoAutor(AuthorType type) {
    return switch (type) {
      case SYSTEM -> TipoAutorPreset.sistema;
      case TEACHER -> TipoAutorPreset.professor;
    };
  }

  private static FreeItemType freeItemType(TipoItemLivre tipo) {
    return switch (tipo) {
      case programa -> FreeItemType.PROGRAM;
      case dominio_url -> FreeItemType.DOMAIN_URL;
    };
  }

  private static TipoItemLivre tipoItemLivre(FreeItemType type) {
    return switch (type) {
      case PROGRAM -> TipoItemLivre.programa;
      case DOMAIN_URL -> TipoItemLivre.dominio_url;
    };
  }
}
