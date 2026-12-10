package br.edu.argos.auth.security.oidc;

import java.util.List;
import java.util.Set;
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
import org.springframework.web.client.RestOperations;

/**
 * Decodifica o access token do Keycloak (SPEC-007, seção 7.2).
 *
 * <p>O JWKS configurado só é buscado quando uma chave é necessária. Não há discovery remoto. O
 * cache padrão do Nimbus e os validadores existentes são preservados. Falha de transporte vira erro
 * de serviço de autenticação e chega ao tratamento 503 dos filtros HTTP.
 */
final class IssuerJwtDecoder implements JwtDecoder {

  static final String TOKEN_TYPE_CLAIM = "typ";
  static final String ACCESS_TOKEN_TYPE = "Bearer";
  static final String AUTHORIZED_PARTY_CLAIM = "azp";

  /** Clients do realm que podem chamar a API (SPEC-007, revisão 1.1.0). */
  static final Set<String> ALLOWED_CLIENTS = Set.of("argos-dashboard", "argos-client");

  private final JwtDecoder delegate;

  IssuerJwtDecoder(String issuerUri, String jwkSetUri, RestOperations rest) {
    this.delegate = new SupplierJwtDecoder(() -> create(issuerUri, jwkSetUri, rest));
  }

  @Override
  public Jwt decode(String token) {
    try {
      return delegate.decode(token);
    } catch (JwtDecoderInitializationException exception) {
      throw new JwtException("Emissor de tokens indisponível.", exception);
    }
  }

  private static JwtDecoder create(String issuerUri, String jwkSetUri, RestOperations rest) {
    var decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).restOperations(rest).build();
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
}
