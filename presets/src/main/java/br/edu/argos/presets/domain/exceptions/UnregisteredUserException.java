package br.edu.argos.presets.domain.exceptions;

/** O usuário do token não pôde ser registrado como autor (SPEC-010, seção 7.4). */
public final class UnregisteredUserException extends PresetException {

  public UnregisteredUserException() {
    super("Usuário sem registro em Usuarios.");
  }
}
