package br.edu.argos.presets.ports;

import br.edu.argos.presets.domain.Preset;
import java.util.List;

/** Página de presets, no formato da lista paginada da SPEC-006. */
public record PresetPage(List<Preset> items, int page, int size, long totalItems, int totalPages) {

  public PresetPage {
    items = List.copyOf(items);
  }
}
