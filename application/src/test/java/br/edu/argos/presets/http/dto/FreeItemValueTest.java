package br.edu.argos.presets.http.dto;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.presets.http.dto.SharedSchemas.FreeItemType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Formato do item livre por tipo (RF-08; Proposta da SPEC-010, seção 7.3). */
class FreeItemValueTest {

  private static jakarta.validation.ValidatorFactory factory;
  private static Validator validator;

  @BeforeAll
  static void createValidator() {
    factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @AfterAll
  static void closeValidator() {
    factory.close();
  }

  @ParameterizedTest(name = "{0} {1} → {2}")
  @CsvSource(
      delimiter = '|',
      value = {
        "program|iaexemplo.exe|true",
        "program|IA Exemplo.EXE|true",
        "program|C:\\Temp\\ia.exe|false",
        "program|pasta/ia.exe|false",
        "program|iaexemplo|false",
        "program|ia.exemplo.invalid|false",
        "domain_url|ia.exemplo.invalid|true",
        "domain_url|IA.Exemplo.invalid|true",
        "domain_url|ia.exemplo.invalid/chat?x=1|true",
        "domain_url|https://ia.exemplo.invalid/chat|true",
        "domain_url|http://ia.exemplo.invalid|true",
        "domain_url|ftp://ia.exemplo.invalid|false",
        "domain_url|localhost|false",
        "domain_url|https://usuario@ia.exemplo.invalid|false",
        "domain_url|ia exemplo.invalid|false",
        "domain_url|iaexemplo.exe|true"
      })
  void validatesTheValueByType(String type, String value, boolean valid) {
    var item = new PresetDtos.FreeItem(FreeItemType.valueOf(type), value);

    var violations = validator.validate(item);

    assertThat(violations.isEmpty()).as(violations.toString()).isEqualTo(valid);
    violations.forEach(
        violation -> assertThat(violation.getPropertyPath().toString()).isEqualTo("value"));
  }
}
