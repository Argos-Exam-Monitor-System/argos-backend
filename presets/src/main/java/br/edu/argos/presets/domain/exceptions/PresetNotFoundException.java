package br.edu.argos.presets.domain.exceptions;

import java.util.UUID;

/** Preset inexistente ou excluído logicamente. */
public final class PresetNotFoundException extends PresetException {

  public PresetNotFoundException(UUID id) {
    super("Preset inexistente ou excluído: " + id);
  }
}
