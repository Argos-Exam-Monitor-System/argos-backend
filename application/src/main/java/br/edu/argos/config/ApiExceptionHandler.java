package br.edu.argos.config;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.util.StringUtils;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.databind.DatabindException;

/**
 * Erros da API em ProblemDetail, no formato publicado no {@code openapi.json} (SPEC-007, seção
 * 7.7). Também atende os filtros do Spring Security, que delegam a resposta de 401, 403 e 503 a
 * este advice pelo {@code HandlerExceptionResolver}.
 *
 * <p>As tarefas donas sinalizam 404, 409 e 422 com {@link ErrorResponseException}: o {@code detail}
 * e a propriedade {@code errors} informados são preservados, e o advice completa {@code type},
 * {@code title} e {@code instance}.
 */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  static final String UNREADABLE_BODY_DETAIL =
      "O corpo da requisição está ausente ou não é um JSON válido.";
  static final String IDENTITY_UNAVAILABLE_DETAIL =
      "Não foi possível validar a credencial agora. Tente novamente.";
  static final String INVALID_VALUE = "valor inválido";
  static final String REQUIRED_VALUE = "deve ser informado";
  static final String BEARER_CHALLENGE = "Bearer";

  private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
  private static final Pattern CAMEL_CASE_BOUNDARY = Pattern.compile("([a-z0-9])([A-Z])");
  private static final DefaultParameterNameDiscoverer PARAMETER_NAMES =
      new DefaultParameterNameDiscoverer();

  /** Falha ao obter a configuração ou as chaves do Keycloak (Q-02 da SPEC-007). */
  @ExceptionHandler(AuthenticationServiceException.class)
  ResponseEntity<ProblemDetail> handleIdentityProviderFailure(
      AuthenticationServiceException exception, HttpServletRequest request) {
    LOGGER.warn(
        "Não foi possível validar um token: {}",
        exception.getCause() == null ? exception.getMessage() : exception.getCause().getMessage());
    var problem = problem(ApiProblem.SERVICE_UNAVAILABLE, request);
    problem.setDetail(IDENTITY_UNAVAILABLE_DETAIL);
    return ResponseEntity.status(problem.getStatus()).body(problem);
  }

  @ExceptionHandler(AuthenticationException.class)
  ResponseEntity<ProblemDetail> handleAuthentication(
      AuthenticationException exception, HttpServletRequest request) {
    return ResponseEntity.status(ApiProblem.UNAUTHORIZED.status())
        .header(HttpHeaders.WWW_AUTHENTICATE, challenge(exception))
        .body(problem(ApiProblem.UNAUTHORIZED, request));
  }

  @ExceptionHandler(AccessDeniedException.class)
  ResponseEntity<ProblemDetail> handleAccessDenied(HttpServletRequest request) {
    return ResponseEntity.status(ApiProblem.FORBIDDEN.status())
        .body(problem(ApiProblem.FORBIDDEN, request));
  }

  /** Exceção não tratada: sem stack trace nem mensagem da exceção na resposta. */
  @ExceptionHandler(Exception.class)
  ResponseEntity<ProblemDetail> handleUnexpected(Exception exception, HttpServletRequest request) {
    LOGGER.error(
        "Erro inesperado em {} {}", request.getMethod(), request.getRequestURI(), exception);
    return ResponseEntity.status(ApiProblem.INTERNAL_ERROR.status())
        .body(problem(ApiProblem.INTERNAL_ERROR, request));
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return validationProblem(
        exception, fieldErrors(exception.getBindingResult()), headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    var errors = new ArrayList<Map<String, String>>();
    for (var result : exception.getParameterValidationResults()) {
      if (result instanceof ParameterErrors parameterErrors) {
        errors.addAll(fieldErrors(parameterErrors));
      } else {
        var name = parameterName(result.getMethodParameter());
        for (MessageSourceResolvable error : result.getResolvableErrors()) {
          errors.add(error(name, error.getDefaultMessage()));
        }
      }
    }
    return validationProblem(exception, errors, headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleHttpMessageNotReadable(
      HttpMessageNotReadableException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    // O campo vem do Jackson; a causa mais específica costuma ser a do parser do tipo.
    for (Throwable cause = exception.getCause(); cause != null; cause = cause.getCause()) {
      if (cause instanceof DatabindException databind && !databind.getPath().isEmpty()) {
        return validationProblem(
            exception, List.of(error(jsonPath(databind), INVALID_VALUE)), headers, request);
      }
    }
    var problem = ApiProblem.VALIDATION_ERROR.toProblemDetail();
    problem.setDetail(UNREADABLE_BODY_DETAIL);
    problem.setInstance(instance(request));
    return handleExceptionInternal(
        exception, problem, headers, ApiProblem.VALIDATION_ERROR.status(), request);
  }

  @Override
  protected ResponseEntity<Object> handleTypeMismatch(
      TypeMismatchException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    var name =
        exception instanceof MethodArgumentTypeMismatchException mismatch
            ? mismatch.getName()
            : exception.getPropertyName();
    return validationProblem(exception, List.of(error(name, INVALID_VALUE)), headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleMissingServletRequestParameter(
      MissingServletRequestParameterException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return validationProblem(
        exception, List.of(error(exception.getParameterName(), REQUIRED_VALUE)), headers, request);
  }

  @Override
  protected ResponseEntity<Object> handleErrorResponseException(
      ErrorResponseException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    // Exceção lançada por uma tarefa dona: preserva o detail e as propriedades informadas.
    var body = exception.getBody();
    ApiProblem.forStatus(body.getStatus())
        .ifPresent(
            problem -> {
              body.setType(problem.type());
              body.setTitle(problem.title());
              if (body.getDetail() == null) {
                body.setDetail(problem.detail());
              }
              var properties = body.getProperties();
              if (problem.carriesErrors()
                  && (properties == null || !properties.containsKey(ApiProblem.ERRORS))) {
                body.setProperty(ApiProblem.ERRORS, List.of());
              }
            });
    return handleExceptionInternal(exception, body, headers, status, request);
  }

  /**
   * Último passo de todas as respostas herdadas: os erros do Spring MVC que não foram tratados
   * acima recebem o tipo, o título e o texto da tabela quando o status está nela (por exemplo o 404
   * de rota inexistente). Os demais (405, 406, 413, 415) ficam com {@code about:blank}.
   */
  @Override
  protected ResponseEntity<Object> createResponseEntity(
      Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
    if (body instanceof ProblemDetail problem) {
      if (!isArgosType(problem)) {
        ApiProblem.forStatus(problem.getStatus())
            .ifPresent(
                known -> {
                  problem.setType(known.type());
                  problem.setTitle(known.title());
                  problem.setDetail(known.detail());
                  if (known.carriesErrors()) {
                    problem.setProperty(ApiProblem.ERRORS, List.of());
                  }
                });
      }
      if (problem.getInstance() == null) {
        problem.setInstance(instance(request));
      }
    }
    return super.createResponseEntity(body, headers, statusCode, request);
  }

  private ResponseEntity<Object> validationProblem(
      Exception exception,
      List<Map<String, String>> errors,
      HttpHeaders headers,
      WebRequest request) {
    var problem = ApiProblem.VALIDATION_ERROR.toProblemDetail();
    problem.setProperty(ApiProblem.ERRORS, errors);
    problem.setInstance(instance(request));
    return handleExceptionInternal(
        exception, problem, headers, ApiProblem.VALIDATION_ERROR.status(), request);
  }

  private static List<Map<String, String>> fieldErrors(Errors result) {
    var errors = new ArrayList<Map<String, String>>();
    for (FieldError error : result.getFieldErrors()) {
      errors.add(error(jsonPath(error.getField()), error.getDefaultMessage()));
    }
    // Regra sobre o corpo inteiro, sem campo específico.
    result.getGlobalErrors().forEach(error -> errors.add(error("", error.getDefaultMessage())));
    return errors;
  }

  private static Map<String, String> error(String field, String message) {
    return Map.of("field", field == null ? "" : field, "message", message == null ? "" : message);
  }

  /** Nome do componente Java no caminho publicado: {@code events[0].connectionId} vira snake. */
  static String jsonPath(String javaPath) {
    return CAMEL_CASE_BOUNDARY.matcher(javaPath).replaceAll("$1_$2").toLowerCase(Locale.ROOT);
  }

  private static String jsonPath(DatabindException exception) {
    var path = new StringBuilder();
    for (var reference : exception.getPath()) {
      if (reference.getPropertyName() != null) {
        if (!path.isEmpty()) {
          path.append('.');
        }
        path.append(reference.getPropertyName());
      } else if (reference.getIndex() >= 0) {
        path.append('[').append(reference.getIndex()).append(']');
      }
    }
    return path.toString();
  }

  private static String parameterName(MethodParameter parameter) {
    var requestParam = parameter.getParameterAnnotation(RequestParam.class);
    if (requestParam != null && StringUtils.hasText(requestParam.name())) {
      return requestParam.name();
    }
    var pathVariable = parameter.getParameterAnnotation(PathVariable.class);
    if (pathVariable != null && StringUtils.hasText(pathVariable.name())) {
      return pathVariable.name();
    }
    parameter.initParameterNameDiscovery(PARAMETER_NAMES);
    return jsonPath(String.valueOf(parameter.getParameterName()));
  }

  private static String challenge(AuthenticationException exception) {
    if (exception instanceof OAuth2AuthenticationException oauth
        && oauth.getError() != null
        && StringUtils.hasText(oauth.getError().getErrorCode())) {
      return BEARER_CHALLENGE + " error=\"" + oauth.getError().getErrorCode() + "\"";
    }
    return BEARER_CHALLENGE;
  }

  private static ProblemDetail problem(ApiProblem apiProblem, HttpServletRequest request) {
    var problem = apiProblem.toProblemDetail();
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }

  private static URI instance(WebRequest request) {
    if (request instanceof NativeWebRequest nativeRequest
        && nativeRequest.getNativeRequest() instanceof HttpServletRequest servletRequest) {
      return URI.create(servletRequest.getRequestURI());
    }
    return null;
  }

  private static boolean isArgosType(ProblemDetail problem) {
    // No Spring 7 o type fica nulo quando ninguém o define.
    var type = problem.getType();
    return type != null && type.toString().startsWith(ApiProblem.TYPE_PREFIX);
  }
}
