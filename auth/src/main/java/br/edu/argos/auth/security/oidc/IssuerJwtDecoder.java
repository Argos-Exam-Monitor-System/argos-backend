package br.edu.argos.auth.security.oidc;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderInitializationException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.web.client.RestTemplate;

/**
 * Decodifica o access token do Keycloak (SPEC-007, seção 7.2).
 *
 * <p>A configuração OIDC e o JWKS só são buscados no primeiro token, então a API sobe com o
 * Keycloak fora do ar. Uma falha nessa busca não fica guardada: a requisição seguinte tenta de
 * novo. A falha vira {@link JwtException}, que o Spring Security trata como erro de serviço de
 * autenticação, e não uma exceção que escaparia da cadeia de filtros.
 */
final class IssuerJwtDecoder implements JwtDecoder {

  static final String TOKEN_TYPE_CLAIM = "typ";
  static final String ACCESS_TOKEN_TYPE = "Bearer";
  static final String AUTHORIZED_PARTY_CLAIM = "azp";

  /** Clients do realm que podem chamar a API (SPEC-007, revisão 1.1.0). */
  static final Set<String> ALLOWED_CLIENTS = Set.of("argos-dashboard", "argos-client");

  private static final Duration TIMEOUT = Duration.ofSeconds(5);

  private final JwtDecoder delegate;

  IssuerJwtDecoder(String issuerUri) {
    this.delegate = new SupplierJwtDecoder(() -> create(issuerUri));
  }

  @Override
  public Jwt decode(String token) {
    try {
      return delegate.decode(token);
    } catch (JwtDecoderInitializationException exception) {
      throw new JwtException("Emissor de tokens indisponível.", exception);
    }
  }

  private static JwtDecoder create(String issuerUri) {
    var decoder = NimbusJwtDecoder.withIssuerLocation(issuerUri).restOperations(rest()).build();
    decoder.setJwtValidator(validator(issuerUri));
    return decoder;
  }

  /**
   * Emissor, validade, {@code sub} presente, {@code typ} igual a {@code Bearer} e {@code azp} igual
   * a um dos clients do ARGOS.
   */
  static OAuth2TokenValidator<Jwt> validator(String issuerUri) {
    return JwtValidators.createDefaultWithValidators(
        List.of(
            new JwtIssuerValidator(issuerUri),
            new JwtClaimValidator<Object>(
                JwtClaimNames.SUB, subject -> subject instanceof String text && !text.isBlank()),
            new JwtClaimValidator<Object>(TOKEN_TYPE_CLAIM, ACCESS_TOKEN_TYPE::equals),
            new JwtClaimValidator<Object>(AUTHORIZED_PARTY_CLAIM, ALLOWED_CLIENTS::contains)));
  }

  private static RestTemplate rest() {
    // Sem limite, um Keycloak travado prenderia as threads das requisições.
    var factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(TIMEOUT);
    factory.setReadTimeout(TIMEOUT);
    return new RestTemplate(factory);
  }
}
