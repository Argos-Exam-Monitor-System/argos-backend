package br.edu.argos.sessions.domain.exceptions;

/** Nenhum código livre depois das tentativas (SPEC-011, seção 7.3), com erro 503. */
public final class AccessCodeUnavailableException extends SessionException {

  public AccessCodeUnavailableException() {
    super("Não foi possível gerar um código de ingresso livre.");
  }
}
