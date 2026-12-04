package br.edu.argos.presets.domain;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Nome e itens informados para criar ou editar um preset (RF-08). */
public record PresetDraft(String name, List<ItemDraft> items) {

  public PresetDraft {
    Objects.requireNonNull(name, "name");
    items = List.copyOf(items);
  }

  /** Item informado: {@code catalogItemId} ou {@code freeItem}. */
  public record ItemDraft(UUID catalogItemId, FreeItem freeItem) {

    PresetItem toItem() {
      return new PresetItem(UUID.randomUUID(), catalogItemId, freeItem);
    }
  }

  List<PresetItem> toItems() {
    return items.stream().map(ItemDraft::toItem).toList();
  }
}
