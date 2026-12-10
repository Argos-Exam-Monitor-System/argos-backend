package br.edu.argos.monitoring.domain;

/**
 * Sequências de {@code from} a {@code to}, inclusive, que faltam na conexão (RNF-21; SPEC-015,
 * P-04).
 */
public record SequenceGap(long from, long to) {

  public SequenceGap {
    if (from < 1 || to < from) {
      throw new IllegalArgumentException("Lacuna inválida.");
    }
  }

  public boolean overlaps(SequenceGap other) {
    return from <= other.to && other.from <= to;
  }
}
