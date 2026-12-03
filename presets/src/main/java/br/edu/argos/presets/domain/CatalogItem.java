package br.edu.argos.presets.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Item do catálogo de blacklist (RF-07).
 *
 * @param rulesJson características de reconhecimento, no JSON publicado em {@code rules}
 */
public record CatalogItem(UUID id, String name, CatalogCategory category, String rulesJson) {

  public CatalogItem {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(category, "category");
    Objects.requireNonNull(rulesJson, "rulesJson");
  }
}
