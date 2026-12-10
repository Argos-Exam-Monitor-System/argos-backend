package br.edu.argos.config;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Tipos, títulos e textos padrão dos erros da API (SPEC-006, seção 7.7; SPEC-007, seção 7.7). A
 * mesma tabela alimenta as respostas em tempo de execução e os exemplos do documento OpenAPI.
 */
enum ApiProblem {
  VALIDATION_ERROR(
      HttpStatus.BAD_REQUEST,
      "validation-error",
      "Requisição inválida",
      "Um ou mais campos são inválidos."),
  UNAUTHORIZED(
      HttpStatus.UNAUTHORIZED,
      "unauthorized",
      "Não autenticado",
      "Credencial ausente, inválida ou expirada."),
  FORBIDDEN(
      HttpStatus.FORBIDDEN,
      "forbidden",
      "Acesso negado",
      "O papel ou a propriedade do recurso não permite esta operação."),
  NOT_FOUND(
      HttpStatus.NOT_FOUND,
      "not-found",
      "Recurso não encontrado",
      "O recurso não existe ou não está visível para o usuário."),
  CONFLICT(
      HttpStatus.CONFLICT,
      "conflict",
      "Conflito de estado",
      "A operação conflita com o estado atual do recurso."),
  UNPROCESSABLE(
      HttpStatus.UNPROCESSABLE_CONTENT,
      "unprocessable",
      "Requisição não processável",
      "Os dados são válidos, mas não podem ser aplicados."),
  RATE_LIMITED(
      HttpStatus.TOO_MANY_REQUESTS,
      "rate-limited",
      "Muitas requisições",
      "Limite temporário atingido. Aguarde o tempo indicado em Retry-After."),
  /** Não aparece no documento OpenAPI, como qualquer falha inesperada. */
  INTERNAL_ERROR(
      HttpStatus.INTERNAL_SERVER_ERROR,
      "internal-error",
      "Erro interno",
      "Erro inesperado. Tente novamente mais tarde."),
  SERVICE_UNAVAILABLE(
      HttpStatus.SERVICE_UNAVAILABLE,
      "service-unavailable",
      "Serviço indisponível",
      "Tente novamente depois do tempo indicado em Retry-After.");

  static final String TYPE_PREFIX = "urn:argos:problem:";
  static final String ERRORS = "errors";

  private final HttpStatus status;
  private final String slug;
  private final String title;
  private final String detail;

  ApiProblem(HttpStatus status, String slug, String title, String detail) {
    this.status = status;
    this.slug = slug;
    this.title = title;
    this.detail = detail;
  }

  static Optional<ApiProblem> forStatus(int status) {
    return Arrays.stream(values()).filter(problem -> problem.status.value() == status).findFirst();
  }

  HttpStatus status() {
    return status;
  }

  URI type() {
    return URI.create(TYPE_PREFIX + slug);
  }

  String title() {
    return title;
  }

  String detail() {
    return detail;
  }

  /** 400 e 422 sempre levam a extensão {@code errors}. */
  boolean carriesErrors() {
    return this == VALIDATION_ERROR || this == UNPROCESSABLE;
  }

  ProblemDetail toProblemDetail() {
    var problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setType(type());
    problem.setTitle(title);
    if (carriesErrors()) {
      problem.setProperty(ERRORS, List.of());
    }
    return problem;
  }
}
