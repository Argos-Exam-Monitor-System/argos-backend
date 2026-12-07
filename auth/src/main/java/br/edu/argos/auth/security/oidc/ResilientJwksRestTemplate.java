package br.edu.argos.auth.security.oidc;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import java.net.URI;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.RequestCallback;
import org.springframework.web.client.ResponseExtractor;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/** Protege apenas o transporte HTTP do JWKS; o cache e a validação permanecem no Nimbus. */
final class ResilientJwksRestTemplate extends RestTemplate {

  private final CircuitBreaker circuit;
  private final Retry retry;

  ResilientJwksRestTemplate(ClientHttpRequestFactory factory, CircuitBreaker circuit, Retry retry) {
    super(factory);
    this.circuit = circuit;
    this.retry = retry;
  }

  @Override
  protected <T> T doExecute(
      URI url,
      String uriTemplate,
      HttpMethod method,
      RequestCallback callback,
      ResponseExtractor<T> extractor) {
    // Circuito externo: uma falha por operação lógica, depois das tentativas do Retry.
    // Circuito aberto rejeita antes de entrar no Retry.
    try {
      return circuit.executeSupplier(
          () ->
              retry.executeSupplier(
                  () -> super.doExecute(url, uriTemplate, method, callback, extractor)));
    } catch (CallNotPermittedException exception) {
      throw new RestClientException("Consulta de chaves temporariamente indisponível.", exception);
    }
  }
}
