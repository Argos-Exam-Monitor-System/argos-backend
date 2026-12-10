package br.edu.argos.presets.domain.exceptions;

/**
 * Edição do preset de outro autor com o mesmo nome do original: a cópia apareceria duplicada na
 * lista (SPEC-030, P-03).
 */
public final class CopyNameUnchangedException extends PresetException {

  public CopyNameUnchangedException() {
    super("A cópia precisa de um nome diferente do original.");
  }
}
