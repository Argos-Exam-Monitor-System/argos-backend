package br.edu.argos.participation.http.controllers;

import br.edu.argos.participation.domain.exceptions.InvalidAccessCodeException;
import br.edu.argos.participation.domain.exceptions.NotParticipationOwnerException;
import br.edu.argos.participation.domain.exceptions.ParticipationConflictException;
import br.edu.argos.participation.domain.exceptions.ParticipationException;
import br.edu.argos.participation.domain.exceptions.ParticipationNotFoundException;
import br.edu.argos.participation.domain.exceptions.UnregisteredUserException;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Falhas da participação em ProblemDetail (SPEC-007, seção 7.7; SPEC-013, seção 7.2). */
final class ParticipationProblems {

  private ParticipationProblems() {}

  static <T> T handle(Supplier<T> action) {
    try {
      return action.get();
    } catch (ParticipationException exception) {
      throw translate(exception);
    }
  }

  static ErrorResponseException translate(ParticipationException exception) {
    return switch (exception) {
      case ParticipationNotFoundException notFound ->
          new ErrorResponseException(HttpStatus.NOT_FOUND);
      case ParticipationConflictException conflict ->
          withDetail(HttpStatus.CONFLICT, conflict.getMessage());
      // A mesma resposta para código inexistente e de sessão finalizada (API-Q-05).
      case InvalidAccessCodeException code ->
          withErrors(HttpStatus.UNPROCESSABLE_CONTENT, "code", code.getMessage());
      case UnregisteredUserException unregistered ->
          withDetail(HttpStatus.FORBIDDEN, unregistered.getMessage());
      case NotParticipationOwnerException notOwner ->
          withDetail(HttpStatus.FORBIDDEN, notOwner.getMessage());
    };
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
