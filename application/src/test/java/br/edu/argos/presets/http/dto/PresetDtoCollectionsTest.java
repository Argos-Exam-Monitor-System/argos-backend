package br.edu.argos.presets.http.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.validation.Validation;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class PresetDtoCollectionsTest {

  @Test
  void requestKeepsItsItemsWhenTheCallerChangesTheOriginalList() {
    var original = new ArrayList<PresetDtos.PresetItemRequest>();
    original.add(null);
    var request = new PresetDtos.PresetRequest("Exemplo", original);

    original.clear();

    assertThat(request.items()).containsExactly((PresetDtos.PresetItemRequest) null);
    assertThatThrownBy(() -> request.items().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void missingItemsStillReachBeanValidation() {
    var request = new PresetDtos.PresetRequest("Exemplo", null);

    try (var factory = Validation.buildDefaultValidatorFactory()) {
      var violations = factory.getValidator().validate(request);
      assertThat(violations)
          .singleElement()
          .satisfies(
              violation -> assertThat(violation.getPropertyPath().toString()).isEqualTo("items"));
    }
  }

  @Test
  void recognitionRulesKeepTheirSnapshotAndAbsentFields() {
    var original = new ArrayList<String>();
    original.add("exemplo.exe");
    original.add(null);
    var rules =
        new SharedSchemas.RecognitionRules(original, null, null, null, null, null, null, null);

    original.clear();

    assertThat(rules.processNames()).containsExactly("exemplo.exe", null);
    assertThat(rules.domains()).isNull();
    assertThatThrownBy(() -> rules.processNames().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
