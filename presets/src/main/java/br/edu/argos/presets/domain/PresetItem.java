package br.edu.argos.presets.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Item de preset: referência a um item do catálogo ou item livre, exatamente um dos dois (DER-010).
 */
public record PresetItem(UUID id, UUID catalogItemId, FreeItem freeItem) {

  public PresetItem {
    Objects.requireNonNull(id, "id");
    if ((catalogItemId == null) == (freeItem == null)) {
      throw new IllegalArgumentException("O item precisa de exatamente um alvo.");
    }
  }

  /** Mesmo alvo, com um id novo. */
  PresetItem withNewId() {
    return new PresetItem(UUID.randomUUID(), catalogItemId, freeItem);
  }
}
