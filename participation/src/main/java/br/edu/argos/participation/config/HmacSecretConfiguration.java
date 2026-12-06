package br.edu.argos.participation.config;

import br.edu.argos.participation.domain.HmacKeyDerivation;
import java.security.SecureRandom;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Segredo de onde as chaves HMAC são derivadas (SPEC-014, P-01 e Q-11). Vem de {@code
 * ARGOS_HMAC_SECRET}, em base64 com pelo menos 32 bytes. Sem ele, a aplicação não sobe, a não ser
 * que {@code argos.security.allow-ephemeral-secrets} seja verdadeiro (profiles {@code local} e
 * {@code test}); aí um segredo efêmero é sorteado. O segredo nunca vai para o log.
 */
@Configuration(proxyBeanMethods = false)
class HmacSecretConfiguration {

  static final String VARIABLE = "ARGOS_HMAC_SECRET";

  private static final SecureRandom RANDOM = new SecureRandom();

  private static final Logger LOG = LoggerFactory.getLogger(HmacSecretConfiguration.class);

  @Bean
  HmacKeyDerivation hmacKeyDerivation(
      @Value("${argos.participation.hmac-secret:}") String secret,
      @Value("${argos.security.allow-ephemeral-secrets:false}") boolean allowEphemeral) {
    if (secret == null || secret.isBlank()) {
      if (!allowEphemeral) {
        throw new IllegalStateException(
            VARIABLE
                + " é obrigatória fora dos profiles local e test: informe um segredo em base64"
                + " com pelo menos 32 bytes.");
      }
      LOG.warn(
          "{} ausente: usando segredo HMAC efêmero. As chaves entregues deixam de poder ser"
              + " recalculadas quando a API reinicia.",
          VARIABLE);
      var ephemeral = new byte[HmacKeyDerivation.MIN_SECRET_BYTES];
      RANDOM.nextBytes(ephemeral);
      return new HmacKeyDerivation(ephemeral);
    }
    byte[] decoded;
    try {
      decoded = Base64.getDecoder().decode(secret.strip());
    } catch (IllegalArgumentException exception) {
      throw new IllegalStateException(VARIABLE + " não está em base64.", exception);
    }
    if (decoded.length < HmacKeyDerivation.MIN_SECRET_BYTES) {
      throw new IllegalStateException(
          VARIABLE + " precisa ter pelo menos " + HmacKeyDerivation.MIN_SECRET_BYTES + " bytes.");
    }
    return new HmacKeyDerivation(decoded);
  }
}
