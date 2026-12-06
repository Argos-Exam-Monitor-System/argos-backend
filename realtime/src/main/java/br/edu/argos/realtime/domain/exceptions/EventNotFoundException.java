package br.edu.argos.realtime.domain.exceptions;

/** Evento inexistente: {@code 404}. */
public final class EventNotFoundException extends RealtimeException {

  public EventNotFoundException() {
    super("Evento inexistente.");
  }
}
