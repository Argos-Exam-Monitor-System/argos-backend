package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.contract.internal.ReportReservationController;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fora dos profiles {@code local} e {@code test}, os controllers de exemplo da T05 não existem: uma
 * rota de exemplo responde 404, e não dados fictícios (SPEC-007, revisão 1.1.0). O contexto sobe
 * sem profile, como em um ambiente compartilhado, com o emissor informado.
 *
 * <p>Até a T28 o teste também chamava uma rota GET de exemplo aberta ao coordenador e esperava 404.
 * Com a visão da coordenação real (SPEC-023), a última rota desse tipo deixou de ser exemplo; a que
 * sobra ({@code GET /api/v1/evidence/{id}/content}, T23) depende de um recurso e da porta de dono,
 * então a garantia é {@link #runsWithoutAnyExampleController()}: nenhum controller de exemplo sobe.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "server.address=127.0.0.1",
      "spring.flyway.enabled=false",
      "argos.security.allow-ephemeral-secrets=true",
      // Sem consumir do broker local da máquina, se houver um (SPEC-015).
      "spring.rabbitmq.listener.simple.auto-startup=false",
      // Banco declarado, nunca alcançado: o contexto sobe com os repositórios JPA de qualquer
      // módulo, sem depender de quais tarefas já criaram portas com banco, e nenhum caso
      // deste teste chega ao banco.
      "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/argos-sem-banco",
      "spring.datasource.username=argos",
      "spring.datasource.password=argos",
      "spring.datasource.hikari.minimum-idle=0",
      "spring.datasource.hikari.initialization-fail-timeout=-1",
      "spring.jpa.hibernate.ddl-auto=none",
      "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
      "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false",
      "spring.autoconfigure.exclude="
          + "org.springframework.modulith.events.jpa.JpaEventPublicationAutoConfiguration,"
          + "org.springframework.modulith.events.config.EventPublicationAutoConfiguration"
    })
class OutsideLocalProfileTest {

  /** Pacote dos controllers de exemplo do contrato (SPEC-006, Opção A). */
  private static final String CONTRACT_PACKAGE = "br.edu.argos.contract";

  @Autowired private ApplicationContext context;

  @DynamicPropertySource
  static void issuer(DynamicPropertyRegistry registry) {
    registry.add(ApiHttpTest.ISSUER_PROPERTY, () -> FakeIssuer.shared().issuer());
  }

  @Test
  void runsWithoutAnyExampleController() {
    assertThat(context.getEnvironment().getActiveProfiles()).isEmpty();
    assertThat(
            context.getBeansWithAnnotation(RestController.class).values().stream()
                .map(bean -> bean.getClass().getName())
                .filter(name -> name.startsWith(CONTRACT_PACKAGE + ".")))
        .containsExactlyInAnyOrder(
            CONTRACT_PACKAGE + ".internal.InternalController",
            ReportReservationController.class.getName());
  }
}
