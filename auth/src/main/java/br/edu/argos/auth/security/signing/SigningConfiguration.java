package br.edu.argos.auth.security.signing;

import br.edu.argos.auth.api.ApiSigner;
import br.edu.argos.auth.api.ProofTokenIssuer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chave ES256 da API e o que a usa: assinatura da blacklist, token da prova e JWKS (SPEC-014,
 * seções 7.4 e 7.5). A chave vem de {@code argos.signing.private-key} ({@code ARGOS_SIGNING_KEY}).
 */
@Configuration(proxyBeanMethods = false)
class SigningConfiguration {

  @Bean
  ApiSigningKey apiSigningKey(
      @Value("${argos.signing.private-key:}") String privateKey,
      @Value("${argos.security.allow-ephemeral-secrets:false}") boolean allowEphemeral) {
    return ApiSigningKey.load(privateKey, allowEphemeral);
  }

  @Bean
  ApiSigner apiSigner(ApiSigningKey key) {
    return new ApiSignatures(key);
  }

  @Bean
  ProofTokenIssuer proofTokenIssuer(ApiSigningKey key) {
    return new JwtProofTokens(key);
  }

  @Bean
  ApiPublicKeys apiPublicKeys(ApiSigningKey key) {
    return new ApiPublicKeys(key);
  }
}
