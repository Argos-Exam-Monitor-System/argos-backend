package br.edu.argos.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.edu.argos.contract.common.ExampleContract;
import br.edu.argos.contract.internal.ReportReservationController;
import br.edu.argos.security.ApiAuthorizationMatrixTest.Rule;
import br.edu.argos.support.ApiHttpTest;
import br.edu.argos.support.FakeIssuer;
import br.edu.argos.support.TestUsers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fora dos profiles {@code local} e {@code test}, os controllers de exemplo da T05 não existem: uma
 * rota de exemplo responde 404, e não dados fictícios (SPEC-007, revisão 1.1.0). O contexto sobe
 * sem profile, como em um ambiente compartilhado, com o emissor informado.
 *
 * <p>A rota verificada é escolhida no classpath, entre as que ainda são exemplo, e não fixada no
 * código: cada tarefa troca o exemplo pela regra real e apaga a anotação {@link ExampleContract}, e
 * uma rota fixa aqui passaria a receber a resposta da tarefa dona (a T12 implementa {@code
 * /api/v1/catalog}, por exemplo). Se nenhuma sobrar, o 404 deixa de ser observável de fora e o
 * teste é pulado; {@link #runsWithoutAnyExampleController()} continua garantindo a regra.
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

  /**
   * Rotas GET ainda servidas por um controller de exemplo e abertas ao coordenador sem verificação
   * de dono, em ordem estável. As regras {@link Rule#DASHBOARD} e {@link Rule#COORDINATION} evitam
   * que a resposta pare num 403 antes de chegar ao 404 e dispensam um recurso existente no banco.
   * Desde a T13 não sobra rota {@code DASHBOARD} de exemplo, e as de coordenação (T28, T52) mantêm
   * o caso.
   */
  private static final List<String> EXAMPLE_ROUTES = exampleDashboardRoutes();

  @Autowired private ApplicationContext context;

  @LocalServerPort private int port;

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

  @Test
  void answersNotFoundForARouteStillServedByAnExample() throws Exception {
    var route = anExampleRoute();
    var token =
        FakeIssuer.shared()
            .accessToken(TestUsers.COORDINATOR, TestUsers.COORDINATOR_REGISTRATION, "coordenador");

    var response = get(route, token);

    assertThat(response.statusCode()).as(route).isEqualTo(404);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    var problem = ApiHttpTest.json(response.body());
    assertThat(problem.path("type").asString()).isEqualTo("urn:argos:problem:not-found");
    assertThat(problem.path("instance").asString()).isEqualTo(route);
  }

  @Test
  void stillRequiresTheTokenBeforeAnything() throws Exception {
    var route = anExampleRoute();

    assertThat(get(route, null).statusCode()).as(route).isEqualTo(401);
  }

  private static String anExampleRoute() {
    assumeTrue(
        !EXAMPLE_ROUTES.isEmpty(),
        () ->
            "Nenhuma rota GET de "
                + CONTRACT_PACKAGE
                + " ainda é de exemplo e aberta pela regra "
                + Rule.DASHBOARD
                + " ou "
                + Rule.COORDINATION
                + ", então o 404 fora dos profiles local e test não é observável por uma chamada."
                + " Quando a última tarefa trocar o exemplo pela regra real, apague estes dois"
                + " casos e deixe runsWithoutAnyExampleController como a garantia da regra.");
    return EXAMPLE_ROUTES.getFirst();
  }

  private static List<String> exampleDashboardRoutes() {
    Set<String> dashboard =
        Set.copyOf(ApiAuthorizationMatrixTest.operationsWith(Rule.DASHBOARD, Rule.COORDINATION));
    var routes = new TreeSet<String>();
    for (var candidate : exampleControllers()) {
      var prefix = prefixOf(candidate);
      for (var method : candidate.getDeclaredMethods()) {
        var mapping = method.getAnnotation(GetMapping.class);
        if (mapping == null) {
          continue;
        }
        for (var path : mapping.value().length == 0 ? new String[] {""} : mapping.value()) {
          var route = prefix + path;
          // Rota com variável de caminho dependeria de um recurso existente; não serve ao 404.
          if (!route.contains("{") && dashboard.contains("GET " + route)) {
            routes.add(route);
          }
        }
      }
    }
    return List.copyOf(routes);
  }

  /** Classes anotadas com {@link ExampleContract}, lidas do classpath com os profiles ativos. */
  private static List<Class<?>> exampleControllers() {
    var environment = new StandardEnvironment();
    environment.setActiveProfiles("local", "test");
    var provider = new ClassPathScanningCandidateComponentProvider(false);
    provider.setEnvironment(environment);
    provider.addIncludeFilter(new AnnotationTypeFilter(ExampleContract.class));
    return provider.findCandidateComponents(CONTRACT_PACKAGE).stream()
        .<Class<?>>map(definition -> load(definition.getBeanClassName()))
        .toList();
  }

  private static Class<?> load(String name) {
    try {
      return ClassUtils.forName(name, OutsideLocalProfileTest.class.getClassLoader());
    } catch (ClassNotFoundException cause) {
      throw new IllegalStateException("controller de exemplo não carregado: " + name, cause);
    }
  }

  private static String prefixOf(Class<?> controller) {
    var mapping = controller.getAnnotation(RequestMapping.class);
    return mapping == null || mapping.value().length == 0 ? "" : mapping.value()[0];
  }

  private HttpResponse<String> get(String path, String token) throws Exception {
    try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
      var builder =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
              .timeout(Duration.ofSeconds(10))
              .GET();
      if (token != null) {
        builder.header("Authorization", "Bearer " + token);
      }
      return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
  }
}
