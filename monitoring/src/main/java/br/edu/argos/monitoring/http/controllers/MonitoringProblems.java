package br.edu.argos.monitoring.http.controllers;

import br.edu.argos.monitoring.domain.exceptions.BrokerOverloadedException;
import br.edu.argos.monitoring.domain.exceptions.BrokerUnavailableException;
import br.edu.argos.monitoring.domain.exceptions.OccurrenceOutsideWindowException;
import br.edu.argos.participation.api.EventSourceRejected;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * Falhas do lote de eventos em ProblemDetail (SPEC-007, seção 7.7; SPEC-015, seção 7.2). O {@code
 * type}, o {@code title} e o {@code instance} são completados pelo tratamento comum da API.
 */
final class MonitoringProblems {

  static final String OUTSIDE_WINDOW = "ocorreu fora do período da sessão";

  private MonitoringProblems() {}

  static <T> T handle(Supplier<T> action) {
    try {
      return action.get();
    } catch (EventSourceRejected rejected) {
      throw switch (rejected.reason()) {
        case NOT_FOUND -> new ErrorResponseException(HttpStatus.NOT_FOUND);
        case FORBIDDEN -> withDetail(HttpStatus.FORBIDDEN, rejected.getMessage());
        case REPLACED, NOT_STARTED -> withDetail(HttpStatus.CONFLICT, rejected.getMessage());
      };
    } catch (OccurrenceOutsideWindowException outside) {
      throw withErrors(
          HttpStatus.UNPROCESSABLE_CONTENT,
          outside.indexes().stream()
              .map(index -> error("events[" + index + "].occurred_at", OUTSIDE_WINDOW))
              .toList());
    } catch (BrokerOverloadedException overloaded) {
      throw retryLater(HttpStatus.TOO_MANY_REQUESTS, overloaded.retryAfter());
    } catch (BrokerUnavailableException unavailable) {
      throw retryLater(HttpStatus.SERVICE_UNAVAILABLE, unavailable.retryAfter());
    }
  }

  static ErrorResponseException withErrors(HttpStatus status, List<Map<String, String>> errors) {
    var problem = ProblemDetail.forStatus(status);
    problem.setProperty("errors", errors);
    return new ErrorResponseException(status, problem, null);
  }

  private static ErrorResponseException withDetail(HttpStatus status, String detail) {
    return new ErrorResponseException(
        status, ProblemDetail.forStatusAndDetail(status, detail), null);
  }

  /** 429 e 503 sempre com {@code Retry-After} em segundos (SPEC-006; MQ-007, MQ-010). */
  private static ErrorResponseException retryLater(HttpStatus status, Duration retryAfter) {
    var exception = new ErrorResponseException(status);
    exception
        .getHeaders()
        .set(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, retryAfter.toSeconds())));
    return exception;
  }

  private static Map<String, String> error(String field, String message) {
    var error = new LinkedHashMap<String, String>();
    error.put("field", field);
    error.put("message", message);
    return error;
  }
}
