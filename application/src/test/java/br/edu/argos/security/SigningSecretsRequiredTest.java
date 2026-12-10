package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.edu.argos.ArgosApplication;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestSigningKeys;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * Fora dos profiles {@code local} e {@code test}, {@code ARGOS_SIGNING_KEY} e {@code
 * ARGOS_HMAC_SECRET} são obrigatórias: sem elas a aplicação não sobe, em vez de assinar com uma
 * chave efêmera (SPEC-014, Q-11). Mesma montagem de {@link IssuerRequiredTest}, com o emissor
 * informado, para que a falta da chave ou do segredo seja a única causa da falha.
 */
class SigningSecretsRequiredTest {

  private static final List<String> WITHOUT_DATABASE =
      List.of(
          "--server.address=127.0.0.1",
          "--server.port=0",
          "--spring.main.banner-mode=off",
          "--spring.flyway.enabled=false",
          "--spring.datasource.url=jdbc:postgresql://127.0.0.1:1/argos-sem-banco",
          "--spring.datasource.username=argos",
          "--spring.datasource.password=argos",
          "--spring.datasource.hikari.minimum-idle=0",
          "--spring.datasource.hikari.initialization-fail-timeout=-1",
          "--spring.jpa.hibernate.ddl-auto=none",
          "--spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
          "--spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false",
          "--spring.autoconfigure.exclude="
              + "org.springframework.modulith.events.jpa.JpaEventPublicationAutoConfiguration,"
              + "org.springframework.modulith.events.config.EventPublicationAutoConfiguration");

  @Test
  void refusesToStartWithoutTheSigningKey() {
    assumeTrue(
        System.getenv("ARGOS_SIGNING_KEY") == null,
        "ARGOS_SIGNING_KEY está definida neste ambiente");

    assertThatThrownBy(() -> start("--argos.participation.hmac-secret=" + secret()))
        .hasStackTraceContaining("ARGOS_SIGNING_KEY");
  }

  @Test
  void refusesToStartWithoutTheHmacSecret() {
    assumeTrue(
        System.getenv("ARGOS_HMAC_SECRET") == null,
        "ARGOS_HMAC_SECRET está definida neste ambiente");

    assertThatThrownBy(() -> start("--argos.signing.private-key=" + TestSigningKeys.opensslPem()))
        .hasStackTraceContaining("ARGOS_HMAC_SECRET");
  }

  private static void start(String argument) {
    var arguments = new ArrayList<>(WITHOUT_DATABASE);
    arguments.add("--spring.security.oauth2.resourceserver.jwt.issuer-uri=" + issuer());
    arguments.add(argument);
    new SpringApplicationBuilder(ArgosApplication.class)
        .run(arguments.toArray(String[]::new))
        .close();
  }

  private static String issuer() {
    return FakeIssuer.shared().issuer();
  }

  /** Segredo sintético de 32 bytes. */
  private static String secret() {
    return Base64.getEncoder().encodeToString(new byte[32]);
  }
}
