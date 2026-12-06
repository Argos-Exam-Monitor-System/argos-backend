package br.edu.argos.participation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Derivação da chave HMAC de cada entrega (SPEC-014, seção 7.5, P-01). */
class HmacKeyDerivationTest {

  private static final UUID CONNECTION = UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f");
  private static final UUID DELIVERY = UUID.fromString("0e1d2c3b-4a59-4687-9564-738291a0b1c2");

  /** Segredo sintético 00 01 … 1f. */
  private static byte[] secret() {
    var secret = new byte[32];
    for (var index = 0; index < secret.length; index++) {
      secret[index] = (byte) index;
    }
    return secret;
  }

  @Test
  void matchesTheIndependentlyComputedVector() {
    // HMAC-SHA256(00..1f, "argos-hmac-key/v1\n<conexão>\n<entrega>"), calculado fora do Java.
    var expected =
        HexFormat.of().parseHex("ea7032e8835b0c1eda3aacb958b0d0e9a829cb6f8ee38b225c6d5281fd09a9ed");

    assertThat(new HmacKeyDerivation(secret()).keyFor(CONNECTION, DELIVERY))
        .hasSize(32)
        .isEqualTo(expected);
  }

  @Test
  void eachDeliveryAndConnectionHasItsOwnKey() {
    var derivation = new HmacKeyDerivation(secret());
    var key = derivation.keyFor(CONNECTION, DELIVERY);

    assertThat(derivation.keyFor(CONNECTION, DELIVERY)).isEqualTo(key);
    assertThat(derivation.keyFor(CONNECTION, UUID.randomUUID())).isNotEqualTo(key);
    assertThat(derivation.keyFor(UUID.randomUUID(), DELIVERY)).isNotEqualTo(key);
    var otherSecret = secret();
    otherSecret[0] = 1;
    assertThat(new HmacKeyDerivation(otherSecret).keyFor(CONNECTION, DELIVERY)).isNotEqualTo(key);
  }

  @Test
  void requiresAtLeastThirtyTwoBytesOfSecret() {
    assertThatThrownBy(() -> new HmacKeyDerivation(new byte[31]))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new HmacKeyDerivation(null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  void keepsACopyOfTheSecret() {
    var secret = secret();
    var derivation = new HmacKeyDerivation(secret);
    var key = derivation.keyFor(CONNECTION, DELIVERY);
    secret[0] = 9;

    assertThat(derivation.keyFor(CONNECTION, DELIVERY)).isEqualTo(key);
  }
}
