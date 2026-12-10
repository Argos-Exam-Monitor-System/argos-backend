package br.edu.argos.presets.domain.exceptions;

/** Somente o autor exclui o próprio preset; o preset do sistema não é excluído pela API. */
public final class PresetDeletionForbiddenException extends PresetException {

  public PresetDeletionForbiddenException() {
    super("Somente o autor exclui o preset.");
  }
}
