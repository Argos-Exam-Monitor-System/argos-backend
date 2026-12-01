package br.edu.argos.contract;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.contract.connection.ConnectionDtos.EventBatchAccepted;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import tools.jackson.databind.json.JsonMapper;

/**
 * Garante snake_case no JSON real (Jackson 3) dos DTOs de contrato, além do documento OpenAPI
 * verificado em {@link OpenApiDocumentTest} (SPEC-006, seção 7.1).
 */
class ContractNamingTest {

  private static final Pattern SNAKE_CASE = Pattern.compile("[a-z][a-z0-9]*(_[a-z0-9]+)*");

  @Test
  void everyRecordComponentAndEnumValueUsesSnakeCase() throws Exception {
    var invalid = new ArrayList<String>();
    var types = contractTypes();

    for (var type : types) {
      if (type.isRecord()) {
        for (var component : type.getRecordComponents()) {
          // @JsonProperty não tem alvo RECORD_COMPONENT; o Java a propaga ao campo privado.
          var property =
              type.getDeclaredField(component.getName()).getAnnotation(JsonProperty.class);
          var name = property == null ? component.getName() : property.value();
          if (!SNAKE_CASE.matcher(name).matches()) {
            invalid.add(type.getSimpleName() + "." + component.getName());
          }
        }
      } else if (type.isEnum()) {
        for (var constant : type.getEnumConstants()) {
          if (!SNAKE_CASE.matcher(((Enum<?>) constant).name()).matches()) {
            invalid.add(type.getSimpleName() + "." + constant);
          }
        }
      }
    }

    assertThat(types).anyMatch(Class::isRecord).anyMatch(Class::isEnum);
    assertThat(invalid).isEmpty();
  }

  @Test
  void jacksonSerializesRecordComponentsWithTheDeclaredNames() {
    var json =
        JsonMapper.builder()
            .build()
            .writeValueAsString(new EventBatchAccepted(2, Instant.parse("2026-12-03T13:05:04Z")));

    assertThat(json).contains("\"received_at\"").doesNotContain("receivedAt");
  }

  private static List<Class<?>> contractTypes() throws ClassNotFoundException {
    var scanner =
        new ClassPathScanningCandidateComponentProvider(false) {
          @Override
          protected boolean isCandidateComponent(AnnotatedBeanDefinition definition) {
            return true;
          }
        };
    scanner.addIncludeFilter((reader, factory) -> true);
    var types = new ArrayList<Class<?>>();
    for (var definition : scanner.findCandidateComponents("br.edu.argos.contract")) {
      types.add(Class.forName(definition.getBeanClassName()));
    }
    return types;
  }
}
