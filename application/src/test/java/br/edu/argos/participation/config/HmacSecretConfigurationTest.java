package br.edu.argos.participation.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

/** {@code ARGOS_HMAC_SECRET} obrigatório fora de local e test (SPEC-014, Q-11). */
class HmacSecretConfigurationTest {

  private final HmacSecretConfiguration configuration = new HmacSecretConfiguration();

  @Test
  void requiresTheSecretUnlessEphemeralIsAllowed() {
    assertThatThrownBy(() -> configuration.hmacKeyDerivation("", false))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ARGOS_HMAC_SECRET");
    assertThatThrownBy(() -> configuration.hmacKeyDerivation(null, false))
        .isInstanceOf(IllegalStateException.class);
    assertThat(configuration.hmacKeyDerivation("", true)).isNotNull();
  }

  @Test
  void rejectsInvalidOrShortSecrets() {
    var shortSecret = Base64.getEncoder().encodeToString(new byte[31]);

    assertThatThrownBy(() -> configuration.hmacKeyDerivation("não-é-base64!", false))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("base64")
        .hasMessageNotContaining("não-é-base64!");
    assertThatThrownBy(() -> configuration.hmacKeyDerivation(shortSecret, true))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("32 bytes");
  }

  @Test
  void usesTheConfiguredSecret() {
    var secret = Base64.getEncoder().encodeToString(new byte[32]);

    var first = configuration.hmacKeyDerivation(secret, false);
    var second = configuration.hmacKeyDerivation(" " + secret + "\n", false);

    var connection = java.util.UUID.randomUUID();
    var delivery = java.util.UUID.randomUUID();
    assertThat(first.keyFor(connection, delivery)).isEqualTo(second.keyFor(connection, delivery));
  }
}
