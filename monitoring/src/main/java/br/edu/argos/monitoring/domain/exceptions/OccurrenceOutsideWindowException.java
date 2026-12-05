package br.edu.argos.monitoring.domain.exceptions;

import java.util.List;

/**
 * Eventos do lote com {@code occurred_at} fora da janela da sessão (RNF-24; SPEC-015, seção 7.3,
 * Q-02): a rota responde 422 com o índice de cada um, e nada é publicado.
 */
public final class OccurrenceOutsideWindowException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final transient List<Integer> indexes;

  public OccurrenceOutsideWindowException(List<Integer> indexes) {
    super("Eventos fora do período da sessão.");
    this.indexes = List.copyOf(indexes);
  }

  /** Posições dos eventos no lote, a partir de 0. */
  public List<Integer> indexes() {
    return indexes;
  }
}
