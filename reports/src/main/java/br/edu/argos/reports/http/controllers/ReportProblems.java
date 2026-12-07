package br.edu.argos.reports.http.controllers;

import br.edu.argos.reports.domain.exceptions.ParticipationNotInSessionException;
import br.edu.argos.reports.domain.exceptions.ReportException;
import br.edu.argos.reports.domain.exceptions.ReportFileCorruptedException;
import br.edu.argos.reports.domain.exceptions.ReportFileUnavailableException;
import br.edu.argos.reports.domain.exceptions.ReportNotFoundException;
import br.edu.argos.reports.domain.exceptions.ReportNotReadyException;
import br.edu.argos.reports.domain.exceptions.SessionNotFoundException;
import br.edu.argos.reports.domain.exceptions.UnregisteredUserException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Falhas dos relatórios em ProblemDetail (SPEC-007, seção 7.7; SPEC-022, seções 7.2 a 7.5). */
final class ReportProblems {

  /** Espera sugerida quando o MinIO está fora (Q-06). */
  static final String RETRY_AFTER_SECONDS = "10";

  private ReportProblems() {}

  static <T> T handle(Supplier<T> action) {
    try {
      return action.get();
    } catch (ReportException exception) {
      throw translate(exception);
    }
  }

  static ErrorResponseException translate(ReportException exception) {
    return switch (exception) {
      case SessionNotFoundException notFound -> new ErrorResponseException(HttpStatus.NOT_FOUND);
      case ReportNotFoundException notFound -> new ErrorResponseException(HttpStatus.NOT_FOUND);
      case ParticipationNotInSessionException other ->
          withErrors(HttpStatus.UNPROCESSABLE_CONTENT, "participation_id", other.getMessage());
      case ReportNotReadyException notReady ->
          withDetail(HttpStatus.CONFLICT, notReady.getMessage());
      case UnregisteredUserException unregistered ->
          withDetail(HttpStatus.FORBIDDEN, unregistered.getMessage());
      case ReportFileUnavailableException unavailable -> {
        var response = new ErrorResponseException(HttpStatus.SERVICE_UNAVAILABLE);
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
        yield response;
      }
      // Sem detalhe na resposta: o log já registrou o relatório (Q-06, Q-16).
      case ReportFileCorruptedException corrupted ->
          new ErrorResponseException(HttpStatus.INTERNAL_SERVER_ERROR);
    };
  }

  private static ErrorResponseException withDetail(HttpStatus status, String detail) {
    return new ErrorResponseException(
        status, ProblemDetail.forStatusAndDetail(status, detail), null);
  }

  private static ErrorResponseException withErrors(
      HttpStatus status, String field, String message) {
    var error = new LinkedHashMap<String, String>();
    error.put("field", field);
    error.put("message", message);
    var problem = ProblemDetail.forStatus(status);
    problem.setProperty("errors", List.of(error));
    return new ErrorResponseException(status, problem, null);
  }
}
