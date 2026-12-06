package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.edu.argos.ArgosApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * Fora do profile {@code local}, {@code KEYCLOAK_ISSUER_URI} é obrigatória: sem ela a aplicação não
 * sobe, em vez de procurar o Keycloak em localhost (SPEC-007, revisão 1.1.0).
 *
 * <p>O banco é declarado e nunca alcançado, com Flyway e validação de schema desligados, para que a
 * falta do emissor seja a única causa possível da falha. Excluir o datasource deixaria o resultado
 * dependente de quais módulos já têm repositórios JPA. Os valores vão como argumentos, e não por
 * {@code properties}, porque argumentos têm precedência sobre o {@code application.yml}.
 */
class IssuerRequiredTest {

  private static final String[] WITHOUT_DATABASE_OR_ISSUER = {
    "--server.address=127.0.0.1",
    "--server.port=0",
    "--spring.main.banner-mode=off",
    "--spring.flyway.enabled=false",
    // Chave de assinatura e segredo HMAC efêmeros: a falta do emissor continua sendo a única causa.
    "--argos.security.allow-ephemeral-secrets=true",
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
        + "org.springframework.modulith.events.config.EventPublicationAutoConfiguration"
  };

  @Test
  void refusesToStartWithoutTheIssuer() {
    assumeTrue(
        System.getenv("KEYCLOAK_ISSUER_URI") == null,
        "KEYCLOAK_ISSUER_URI está definida neste ambiente");

    assertThatThrownBy(
            () ->
                new SpringApplicationBuilder(ArgosApplication.class)
                    .run(WITHOUT_DATABASE_OR_ISSUER)
                    .close())
        .hasStackTraceContaining("KEYCLOAK_ISSUER_URI");
  }
}
