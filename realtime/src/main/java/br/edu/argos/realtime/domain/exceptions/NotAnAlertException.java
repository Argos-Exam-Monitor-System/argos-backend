package br.edu.argos.realtime.domain.exceptions;

/** Só alertas são marcados como analisados: {@code 422} (SPEC-018, Q-04 e Q-11). */
public final class NotAnAlertException extends RealtimeException {

  public NotAnAlertException() {
    super("O evento não é um alerta.");
  }
}
