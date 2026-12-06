package br.edu.argos.monitoring.domain.integrity;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.EventClassification;
import br.edu.argos.monitoring.domain.integrity.ChainVerification.Outcome;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;

/**
 * Conferência da cadeia de HMAC (RNF-21; SPEC-015, seção 7.8): escolha da chave e do {@code
 * hmac_anterior} (P-01, opção a). Chaves e eventos sintéticos.
 */
class ChainVerificationTest {

  private static final UUID CONNECTION = UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e5f");
  private static final UUID FIRST_DELIVERY =
      UUID.fromString("00000000-0000-4000-8000-0000000000d1");
  private static final UUID SECOND_DELIVERY =
      UUID.fromString("00000000-0000-4000-8000-0000000000d2");
  private static final String FIRST_KEY = "ZXhlbXBsby1kZS1jaGF2ZS1obWFjLTMyLWJ5dGVzISE=";
  private static final String SECOND_KEY = "b3V0cmEtY2hhdmUtaG1hYy1kZS0zMi1ieXRlcyEhISE=";
  private static final BiFunction<UUID, UUID, String> KEYS =
      (connection, delivery) -> delivery.equals(FIRST_DELIVERY) ? FIRST_KEY : SECOND_KEY;
  private static final Instant AT = Instant.parse("2026-12-03T13:05:03Z");

  private static final KeyPeriods ONE_KEY =
      new KeyPeriods(List.of(new KeyDelivery(FIRST_DELIVERY, 1, AT)));
  private static final KeyPeriods ROTATED =
      new KeyPeriods(
          List.of(new KeyDelivery(FIRST_DELIVERY, 1, AT), new KeyDelivery(SECOND_DELIVERY, 3, AT)));

  @Test
  void firstEventOfAPeriodUsesTheGenesisAndTheNextOnesThePreviousHmac() {
    var first = signed(1, EventChainHmac.GENESIS, FIRST_KEY);
    var second = signed(2, first.hmac(), FIRST_KEY);

    assertThat(ChainVerification.verify(first, Optional.empty(), ONE_KEY, KEYS))
        .isEqualTo(Outcome.VALID);
    assertThat(ChainVerification.verify(second, Optional.of(first), ONE_KEY, KEYS))
        .isEqualTo(Outcome.VALID);
  }

  @Test
  void aNewKeyStartsANewChain() {
    var second = signed(2, signed(1, EventChainHmac.GENESIS, FIRST_KEY).hmac(), FIRST_KEY);
    var third = signed(3, EventChainHmac.GENESIS, SECOND_KEY);
    var chainedAcrossKeys = signed(3, second.hmac(), SECOND_KEY);

    assertThat(ChainVerification.verify(third, Optional.of(second), ROTATED, KEYS))
        .isEqualTo(Outcome.VALID);
    assertThat(ChainVerification.verify(chainedAcrossKeys, Optional.of(second), ROTATED, KEYS))
        .isEqualTo(Outcome.INVALID);
    assertThat(ChainVerification.startsPeriod(third, ROTATED)).isTrue();
    assertThat(ChainVerification.startsPeriod(second, ROTATED)).isFalse();
  }

  @Test
  void waitsForTheMissingPrevious() {
    var second = signed(2, "1".repeat(64), FIRST_KEY);

    assertThat(ChainVerification.verify(second, Optional.empty(), ONE_KEY, KEYS))
        .isEqualTo(Outcome.PENDING);
  }

  @Test
  void rejectsATamperedEventAnUnsignedPreviousAndAnUncoveredSequence() {
    var first = signed(1, EventChainHmac.GENESIS, FIRST_KEY);
    var tampered =
        new ClientEvent(
            first.id(),
            CONNECTION,
            1,
            AT,
            "process_started",
            EventClassification.ALERT,
            null,
            2,
            Map.of("name", "iaexemplo.exe"),
            first.hmac(),
            null,
            null);
    var unsignedFirst = unsigned(1);
    var afterUnsigned = signed(2, EventChainHmac.GENESIS, FIRST_KEY);
    var late = new KeyPeriods(List.of(new KeyDelivery(FIRST_DELIVERY, 5, AT)));

    assertThat(ChainVerification.verify(tampered, Optional.empty(), ONE_KEY, KEYS))
        .isEqualTo(Outcome.INVALID);
    assertThat(ChainVerification.verify(afterUnsigned, Optional.of(unsignedFirst), ONE_KEY, KEYS))
        .isEqualTo(Outcome.INVALID);
    assertThat(ChainVerification.verify(first, Optional.empty(), late, KEYS))
        .isEqualTo(Outcome.INVALID);
    assertThat(ChainVerification.verify(first, Optional.empty(), new KeyPeriods(List.of()), KEYS))
        .isEqualTo(Outcome.INVALID);
  }

  @Test
  void unsignedEventHasNothingToVerify() {
    assertThat(ChainVerification.verify(unsigned(4), Optional.empty(), ONE_KEY, KEYS))
        .isEqualTo(Outcome.UNSIGNED);
  }

  @Test
  void theLatestDeliveryWinsATieOnTheSameSequence() {
    var earlier = new KeyDelivery(FIRST_DELIVERY, 1, AT);
    var later = new KeyDelivery(SECOND_DELIVERY, 1, AT.plusSeconds(1));

    assertThat(new KeyPeriods(List.of(later, earlier)).keyFor(7)).contains(later);
    assertThat(new KeyPeriods(List.of(earlier, later)).keyFor(7)).contains(later);
    assertThat(new KeyPeriods(List.of(new KeyDelivery(FIRST_DELIVERY, 3, AT))).keyFor(2)).isEmpty();
  }

  private static ClientEvent signed(long sequence, String previousHmac, String key) {
    var draft = event(sequence, null);
    return event(sequence, EventChainHmac.compute(key, previousHmac, draft.hmacInput()), draft);
  }

  private static ClientEvent unsigned(long sequence) {
    return event(sequence, null);
  }

  private static ClientEvent event(long sequence, String hmac) {
    return new ClientEvent(
        UUID.nameUUIDFromBytes(("evento-" + sequence).getBytes()),
        CONNECTION,
        sequence,
        AT.plusSeconds(sequence),
        "process_started",
        EventClassification.ALERT,
        "Programa de IA Exemplo",
        2,
        Map.of("name", "iaexemplo.exe"),
        hmac,
        null,
        null);
  }

  private static ClientEvent event(long sequence, String hmac, ClientEvent draft) {
    return new ClientEvent(
        draft.id(),
        draft.connectionId(),
        sequence,
        draft.occurredAt(),
        draft.type(),
        draft.classification(),
        draft.blacklistItem(),
        draft.blacklistVersion(),
        draft.data(),
        hmac,
        draft.evidenceId(),
        draft.evidenceSha256());
  }
}
