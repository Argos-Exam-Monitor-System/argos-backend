package br.edu.argos.realtime.http.controllers;

import br.edu.argos.realtime.domain.exceptions.EventNotFoundException;
import br.edu.argos.realtime.domain.exceptions.NotAnAlertException;
import br.edu.argos.realtime.domain.exceptions.RealtimeException;
import br.edu.argos.realtime.domain.exceptions.SessionNotFoundException;
import br.edu.argos.realtime.domain.exceptions.UnregisteredUserException;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Falhas das rotas do {@code realtime} em ProblemDetail (SPEC-007, seção 7.7; SPEC-018). */
final class RealtimeProblems {

  private RealtimeProblems() {}

  static <T> T handle(Supplier<T> action) {
    try {
      return action.get();
    } catch (RealtimeException exception) {
      throw translate(exception);
    }
  }

  static ErrorResponseException translate(RealtimeException exception) {
    return switch (exception) {
      case SessionNotFoundException notFound -> new ErrorResponseException(HttpStatus.NOT_FOUND);
      case EventNotFoundException notFound -> new ErrorResponseException(HttpStatus.NOT_FOUND);
      case NotAnAlertException notAlert ->
          withDetail(HttpStatus.UNPROCESSABLE_CONTENT, notAlert.getMessage());
      case UnregisteredUserException unregistered ->
          withDetail(HttpStatus.FORBIDDEN, unregistered.getMessage());
    };
  }

  private static ErrorResponseException withDetail(HttpStatus status, String detail) {
    return new ErrorResponseException(
        status, ProblemDetail.forStatusAndDetail(status, detail), null);
  }
}
