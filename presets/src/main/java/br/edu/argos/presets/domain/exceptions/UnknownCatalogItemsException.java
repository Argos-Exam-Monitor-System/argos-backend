package br.edu.argos.presets.domain.exceptions;

import java.util.List;

/** Itens que apontam para um item do catálogo inexistente ou inativo. */
public final class UnknownCatalogItemsException extends PresetException {

  private final List<Integer> positions;

  /**
   * @param positions posições dos itens, a partir de 0, na ordem informada
   */
  public UnknownCatalogItemsException(List<Integer> positions) {
    super("Item de catálogo inexistente ou inativo.");
    this.positions = List.copyOf(positions);
  }

  public List<Integer> positions() {
    return positions;
  }
}
