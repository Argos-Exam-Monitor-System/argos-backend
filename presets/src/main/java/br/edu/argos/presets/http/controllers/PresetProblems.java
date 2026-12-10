package br.edu.argos.presets.http.controllers;

import br.edu.argos.presets.domain.exceptions.CopyNameUnchangedException;
import br.edu.argos.presets.domain.exceptions.PresetDeletionForbiddenException;
import br.edu.argos.presets.domain.exceptions.PresetException;
import br.edu.argos.presets.domain.exceptions.PresetNotFoundException;
import br.edu.argos.presets.domain.exceptions.UnknownCatalogItemsException;
import br.edu.argos.presets.domain.exceptions.UnregisteredUserException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * Tradução das falhas de presets nas respostas da SPEC-007, seção 7.7. O {@code
 * ApiExceptionHandler} completa {@code type}, {@code title} e {@code instance}.
 */
final class PresetProblems {

  static final String UNKNOWN_CATALOG_ITEM = "item de catálogo inexistente ou inativo";
  static final String DELETE_FORBIDDEN = "Somente o autor pode excluir o preset.";
  static final String COPY_NAME_UNCHANGED = "altere o nome para criar a sua cópia";
  static final String UNREGISTERED_USER =
      "Não foi possível registrar o usuário: o token não traz uma matrícula válida.";

  private PresetProblems() {}

  static ErrorResponseException translate(PresetException exception) {
    return switch (exception) {
      case PresetNotFoundException notFound -> new ErrorResponseException(HttpStatus.NOT_FOUND);
      case PresetDeletionForbiddenException forbidden -> forbidden(DELETE_FORBIDDEN);
      case UnregisteredUserException unregistered -> forbidden(UNREGISTERED_USER);
      case UnknownCatalogItemsException unknown -> unprocessable(unknown);
      case CopyNameUnchangedException unchanged -> copyNameUnchanged();
    };
  }

  private static ErrorResponseException forbidden(String detail) {
    return new ErrorResponseException(
        HttpStatus.FORBIDDEN, ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, detail), null);
  }

  private static ErrorResponseException copyNameUnchanged() {
    var problem = ProblemDetail.forStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    problem.setProperty("errors", List.of(Map.of("field", "name", "message", COPY_NAME_UNCHANGED)));
    return new ErrorResponseException(HttpStatus.UNPROCESSABLE_CONTENT, problem, null);
  }

  private static ErrorResponseException unprocessable(UnknownCatalogItemsException exception) {
    var problem = ProblemDetail.forStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    problem.setProperty(
        "errors",
        exception.positions().stream()
            .map(
                index ->
                    Map.of(
                        "field",
                        "items[" + index + "].catalog_item_id",
                        "message",
                        UNKNOWN_CATALOG_ITEM))
            .toList());
    return new ErrorResponseException(HttpStatus.UNPROCESSABLE_CONTENT, problem, null);
  }
}
