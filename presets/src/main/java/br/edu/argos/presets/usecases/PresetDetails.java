package br.edu.argos.presets.usecases;

import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.presets.domain.CatalogItem;
import br.edu.argos.presets.domain.Preset;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Preset com o que a resposta exibe: o autor e os itens do catálogo referenciados.
 *
 * @param author autor registrado; {@code null} nos presets do sistema
 * @param owned o usuário da requisição é o autor (SPEC-030, P-04)
 */
public record PresetDetails(
    Preset preset, UserSummary author, Map<UUID, CatalogItem> catalogItems, boolean owned) {

  public PresetDetails {
    Objects.requireNonNull(preset, "preset");
    catalogItems = Map.copyOf(catalogItems);
  }

  public Optional<UserSummary> authorIfPresent() {
    return Optional.ofNullable(author);
  }
}
