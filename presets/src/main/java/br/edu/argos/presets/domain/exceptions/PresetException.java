package br.edu.argos.presets.domain.exceptions;

/** Falha de uma regra de catálogo ou de preset, traduzida em ProblemDetail pela camada HTTP. */
public abstract sealed class PresetException extends RuntimeException
    permits PresetNotFoundException,
        PresetDeletionForbiddenException,
        UnknownCatalogItemsException,
        UnregisteredUserException,
        CopyNameUnchangedException {

  protected PresetException(String message) {
    super(message);
  }
}
