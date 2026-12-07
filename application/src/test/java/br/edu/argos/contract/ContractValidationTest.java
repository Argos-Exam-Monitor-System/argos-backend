package br.edu.argos.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.core.type.filter.TypeFilter;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Bean Validation dos controllers e DTOs de contrato (SPEC-007, seção 7.8): os de exemplo da T05 e
 * os que as tarefas donas já moveram para os módulos (SPEC-006, seção 7.2).
 */
class ContractValidationTest {

  /**
   * Pacotes com controllers e DTOs da API. A T12 moveu catálogo e presets para {@code presets}, a
   * T13 moveu a sessão para {@code sessions}, a T14 e a T15 moveram a participação e o heartbeat
   * para {@code participation}, a T20 moveu o lote de eventos para {@code monitoring} e a T27 moveu
   * os relatórios para {@code reports}.
   */
  static final List<String> API_PACKAGES =
      List.of(
          "br.edu.argos.contract",
          "br.edu.argos.presets.http",
          "br.edu.argos.sessions.http",
          "br.edu.argos.participation.http",
          "br.edu.argos.monitoring.http",
          "br.edu.argos.reports.http");

  @Test
  void everyRequestBodyIsValidated() throws Exception {
    var missing = new ArrayList<String>();
    var bodies = 0;
    for (var controller : types(new AnnotationTypeFilter(RestController.class))) {
      for (var method : controller.getDeclaredMethods()) {
        for (var parameter : method.getParameters()) {
          if (parameter.isAnnotationPresent(RequestBody.class)) {
            bodies++;
            if (!parameter.isAnnotationPresent(Valid.class)) {
              missing.add(controller.getSimpleName() + "." + method.getName());
            }
          }
        }
      }
    }

    assertThat(bodies).isEqualTo(15);
    assertThat(missing).isEmpty();
  }

  /**
   * O advice converte o caminho Java do erro em snake_case. Isso só vale se cada nome publicado for
   * o nome do componente em snake_case.
   */
  @Test
  void publishedNamesAreTheComponentNamesInSnakeCase() throws Exception {
    var divergent = new ArrayList<String>();
    for (var type : types((reader, factory) -> true)) {
      if (!type.isRecord()) {
        continue;
      }
      for (var component : type.getRecordComponents()) {
        var property = type.getDeclaredField(component.getName()).getAnnotation(JsonProperty.class);
        var snake =
            component.getName().replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
        if (property != null && !property.value().equals(snake)) {
          divergent.add(type.getSimpleName() + "." + component.getName());
        }
      }
    }

    assertThat(divergent).isEmpty();
  }

  private static List<Class<?>> types(TypeFilter filter) throws ClassNotFoundException {
    var scanner =
        new ClassPathScanningCandidateComponentProvider(false) {
          @Override
          protected boolean isCandidateComponent(AnnotatedBeanDefinition definition) {
            return true;
          }
        };
    // Os controllers de exemplo só existem nos profiles local e test (@ExampleContract).
    var environment = new StandardEnvironment();
    environment.setActiveProfiles("test");
    scanner.setEnvironment(environment);
    scanner.addIncludeFilter(filter);
    var types = new ArrayList<Class<?>>();
    for (var basePackage : API_PACKAGES) {
      for (var definition : scanner.findCandidateComponents(basePackage)) {
        types.add(Class.forName(definition.getBeanClassName()));
      }
    }
    return types;
  }
}
