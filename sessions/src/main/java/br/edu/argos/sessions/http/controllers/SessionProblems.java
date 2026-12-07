package br.edu.argos.sessions.http.controllers;

import br.edu.argos.sessions.domain.exceptions.AccessCodeUnavailableException;
import br.edu.argos.sessions.domain.exceptions.DeadlineOutOfRangeException;
import br.edu.argos.sessions.domain.exceptions.PresetUnavailableException;
import br.edu.argos.sessions.domain.exceptions.SessionConflictException;
import br.edu.argos.sessions.domain.exceptions.SessionException;
import br.edu.argos.sessions.domain.exceptions.SessionNotFoundException;
import br.edu.argos.sessions.domain.exceptions.UnregisteredUserException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * Tradução das falhas da sessão nas respostas da SPEC-007, seção 7.7. O {@code ApiExceptionHandler}
 * completa {@code type}, {@code title} e {@code instance}.
 */
final class SessionProblems {

  static final String PRESET_UNAVAILABLE = "preset inexistente ou excluído";
  static final String PERIOD_ENDS_BEFORE_START = "deve ser igual ou posterior a from";
  static final String UNREGISTERED_USER =
      "Não foi possível registrar o usuário: o token não traz uma matrícula válida.";

  private SessionProblems() {}

  static ErrorResponseException translate(SessionException exception) {
    return switch (exception) {
      case SessionNotFoundException notFound -> new ErrorResponseException(HttpStatus.NOT_FOUND);
      case SessionConflictException conflict ->
          withDetail(HttpStatus.CONFLICT, conflict.getMessage());
      case PresetUnavailableException preset ->
          withErrors(HttpStatus.UNPROCESSABLE_CONTENT, "preset_id", PRESET_UNAVAILABLE);
      case DeadlineOutOfRangeException deadline ->
          withErrors(HttpStatus.BAD_REQUEST, "deadline", deadline.getMessage());
      case UnregisteredUserException unregistered ->
          withDetail(HttpStatus.FORBIDDEN, UNREGISTERED_USER);
      case AccessCodeUnavailableException unavailable ->
          new ErrorResponseException(HttpStatus.SERVICE_UNAVAILABLE);
    };
  }

  /** {@code to} antes de {@code from} na visão institucional (SPEC-023, Q-04). */
  static ErrorResponseException periodEndsBeforeStart() {
    return withErrors(HttpStatus.BAD_REQUEST, "to", PERIOD_ENDS_BEFORE_START);
  }

  private static ErrorResponseException withDetail(HttpStatus status, String detail) {
    return new ErrorResponseException(
        status, ProblemDetail.forStatusAndDetail(status, detail), null);
  }

  private static ErrorResponseException withErrors(
      HttpStatus status, String field, String message) {
    var problem = ProblemDetail.forStatus(status);
    problem.setProperty("errors", List.of(Map.of("field", field, "message", message)));
    return new ErrorResponseException(status, problem, null);
  }
}
