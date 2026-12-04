package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.edu.argos.ArgosApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * Fora do profile {@code local}, {@code KEYCLOAK_ISSUER_URI} é obrigatória: sem ela a aplicação não
 * sobe, em vez de procurar o Keycloak em localhost (SPEC-007, revisão 1.1.0).
 */
class IssuerRequiredTest {

  @Test
  void refusesToStartWithoutTheIssuer() {
    assumeTrue(
        System.getenv("KEYCLOAK_ISSUER_URI") == null,
        "KEYCLOAK_ISSUER_URI está definida neste ambiente");

    assertThatThrownBy(
            () ->
                new SpringApplicationBuilder(ArgosApplication.class)
                    .properties(
                        "server.address=127.0.0.1",
                        "server.port=0",
                        "spring.main.banner-mode=off",
                        "spring.flyway.enabled=false",
                        "spring.autoconfigure.exclude="
                            + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
                            + "org.springframework.modulith.events.jpa.JpaEventPublicationAutoConfiguration,"
                            + "org.springframework.modulith.events.config.EventPublicationAutoConfiguration")
                    .run()
                    .close())
        .hasStackTraceContaining("KEYCLOAK_ISSUER_URI");
  }
}
