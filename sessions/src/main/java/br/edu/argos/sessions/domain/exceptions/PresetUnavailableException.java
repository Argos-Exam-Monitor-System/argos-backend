package br.edu.argos.sessions.domain.exceptions;

/** Preset inexistente ou excluído (PT-PD-08), na criação ou na troca (422). */
public final class PresetUnavailableException extends SessionException {

  public PresetUnavailableException() {
    super("Preset inexistente ou excluído.");
  }
}
