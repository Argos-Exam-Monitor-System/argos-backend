package br.edu.argos.presets.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.presets.domain.Preset;
import br.edu.argos.presets.domain.PresetItem;
import br.edu.argos.presets.ports.CatalogStore;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Junta a cada preset o autor e os itens do catálogo, com uma consulta para cada um. */
@Component
class PresetDetailsLoader {

  private final UserDirectory users;
  private final CatalogStore catalog;

  PresetDetailsLoader(UserDirectory users, CatalogStore catalog) {
    this.users = users;
    this.catalog = catalog;
  }

  /**
   * Usuário da requisição, se já registrado, sem registrá-lo (SPEC-011, seção 7.2); {@code null}
   * quando ainda não há registro.
   */
  UUID currentUserId() {
    return users.findCurrentUser().map(UserSummary::id).orElse(null);
  }

  /**
   * @param viewerId usuário da requisição, para o {@code owned}; {@code null} quando não registrado
   */
  PresetDetails load(Preset preset, UUID viewerId) {
    return loadAll(List.of(preset), viewerId).getFirst();
  }

  List<PresetDetails> loadAll(List<Preset> presets, UUID viewerId) {
    var authors =
        users.findByIds(
            presets.stream().map(Preset::authorId).filter(Objects::nonNull).distinct().toList());
    var catalogItems =
        catalog.findByIds(
            presets.stream()
                .flatMap(preset -> preset.items().stream())
                .map(PresetItem::catalogItemId)
                .filter(Objects::nonNull)
                .distinct()
                .toList());
    return presets.stream()
        .map(
            preset ->
                new PresetDetails(
                    preset,
                    preset.authorId() == null ? null : authors.get(preset.authorId()),
                    catalogItems,
                    viewerId != null && preset.isAuthoredBy(viewerId)))
        .toList();
  }
}
