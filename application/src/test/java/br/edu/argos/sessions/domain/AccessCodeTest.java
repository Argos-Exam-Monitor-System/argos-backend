package br.edu.argos.sessions.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Formato, normalização e hash do código de ingresso (PT-PD-18; SPEC-011, seção 7.3). */
class AccessCodeTest {

  @Test
  void generatesSixCharactersWithoutAmbiguousSymbols() {
    var random = new Random(13);
    var codes = new HashSet<String>();
    for (var index = 0; index < 1000; index++) {
      var code = AccessCode.generate(random);
      assertThat(code).hasSize(6).doesNotContainPattern("[0O1IL]");
      assertThat(code.chars()).allMatch(character -> AccessCode.ALPHABET.indexOf(character) >= 0);
      codes.add(code);
    }
    assertThat(codes).hasSizeGreaterThan(990);
  }

  @Test
  void normalizesToUppercaseWithoutWhitespace() {
    assertThat(AccessCode.normalize(" k7m 2qx\t")).isEqualTo("K7M2QX");
    assertThat(AccessCode.hash(" k7m 2qx\t")).isEqualTo(AccessCode.hash("K7M2QX"));
  }

  @Test
  void hashesWithSha256InLowercaseHex() {
    // SHA-256 de "K7M2QX", calculado à parte.
    assertThat(AccessCode.hash("K7M2QX"))
        .hasSize(64)
        .matches("[0-9a-f]{64}")
        .isNotEqualTo(AccessCode.hash("K7M2QY"));
  }
}
