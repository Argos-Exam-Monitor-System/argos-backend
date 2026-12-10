package br.edu.argos.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Respostas de 401, 403 e 503 dos filtros do Spring Security, que acontecem antes do Spring MVC
 * (SPEC-007, seção 7.7). Elas são entregues ao {@link ApiExceptionHandler} pelo {@code
 * HandlerExceptionResolver}, para que o corpo seja o mesmo ProblemDetail das demais respostas.
 */
@Component
class ProblemResponses
    implements AuthenticationEntryPoint, AccessDeniedHandler, AuthenticationFailureHandler {

  static final String CLOSED_ROUTE = "Rota fechada até a tarefa dona.";

  private final HandlerExceptionResolver resolver;

  ProblemResponses(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
    this.resolver = resolver;
  }

  /** 401 sem token ou com token inválido. */
  @Override
  public void commence(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {
    resolve(request, response, exception, HttpServletResponse.SC_UNAUTHORIZED);
  }

  /** 403 com token válido sem o papel ou a propriedade exigidos. */
  @Override
  public void handle(
      HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
      throws IOException {
    resolve(request, response, exception, HttpServletResponse.SC_FORBIDDEN);
  }

  /** Falha do filtro do Bearer: 401, ou 503 quando o Keycloak não respondeu. */
  @Override
  public void onAuthenticationFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {
    resolve(request, response, exception, HttpServletResponse.SC_UNAUTHORIZED);
  }

  /** Rotas fechadas: 403 com ou sem token, porque o token não é lido nelas. */
  void forbidden(HttpServletRequest request, HttpServletResponse response, Exception ignored)
      throws IOException {
    handle(request, response, new AccessDeniedException(CLOSED_ROUTE));
  }

  void reportReservationKeyRequired(
      HttpServletRequest request, HttpServletResponse response, boolean configured)
      throws IOException {
    var status = configured ? HttpStatus.UNAUTHORIZED : HttpStatus.SERVICE_UNAVAILABLE;
    var problem =
        ProblemDetail.forStatusAndDetail(
            status,
            configured
                ? "Uma chave válida de reserva de relatórios é obrigatória."
                : "A API interna de reserva de relatórios está indisponível.");
    if (configured) {
      response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "ApiKey");
    }
    resolve(request, response, new ErrorResponseException(status, problem, null), status.value());
  }

  private void resolve(
      HttpServletRequest request, HttpServletResponse response, Exception exception, int fallback)
      throws IOException {
    if (resolver.resolveException(request, response, null, exception) == null) {
      response.sendError(fallback);
    }
  }
}
