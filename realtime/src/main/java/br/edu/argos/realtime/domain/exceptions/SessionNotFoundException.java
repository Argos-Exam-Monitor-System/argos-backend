package br.edu.argos.realtime.domain.exceptions;

/** Sessão inexistente: {@code 404}. */
public final class SessionNotFoundException extends RealtimeException {

  public SessionNotFoundException() {
    super("Sessão inexistente.");
  }
}
