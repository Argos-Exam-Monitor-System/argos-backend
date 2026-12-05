package br.edu.argos.participation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Comparação do usuário do Windows com a matrícula (RN-05A; SPEC-013, Q-05). */
class WindowsUserTest {

  @ParameterizedTest(name = "{0} × {1} → divergente: {2}")
  @CsvSource(
      delimiter = '|',
      value = {
        "20260000001 | 20260000001 | false",
        "'  20260000001  ' | 20260000001 | false",
        "LAB\\20260000001 | 20260000001 | false",
        "20260000001@lab.local | 20260000001 | false",
        "LAB\\AB12345@LAB.LOCAL | ab12345 | false",
        "20260000002 | 20260000001 | true",
        "aluno.exemplo | 20260000001 | true",
        "LAB\\outro | 20260000001 | true",
        "20260000001 | '' | true",
      })
  void comparesTheNormalizedUser(String windowsUser, String registration, boolean differs) {
    assertThat(WindowsUser.differsFrom(windowsUser, registration)).isEqualTo(differs);
  }
}
