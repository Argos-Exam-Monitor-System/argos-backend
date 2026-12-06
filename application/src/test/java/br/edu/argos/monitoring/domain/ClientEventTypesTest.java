package br.edu.argos.monitoring.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Catálogo de {@code type} do cliente (API-Q-10; SPEC-015, seção 7.6). */
class ClientEventTypesTest {

  @Test
  void hasTheTwentyClientTypesOfTheContract() {
    assertThat(ClientEventTypes.ALL)
        .hasSize(20)
        .contains("process_started", "window_focus_changed", "client_tampering_detected");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "participant_disconnected",
        "participant_reconnected",
        "participant_left",
        "windows_user_mismatch",
        "hmac_key_reissued",
        "event_chain_broken",
        "client_restarted_offline",
        "evidence_missing",
        "PROCESS_STARTED",
        ""
      })
  void serverTypesAndUnknownTypesAreNotClientTypes(String type) {
    assertThat(ClientEventTypes.isClientType(type)).isFalse();
  }

  @Test
  void generalSignalsAreClientTypesWithACatalogItem() {
    assertThat(ClientEventTypes.isGeneralSignal("window_hidden_from_capture")).isTrue();
    assertThat(ClientEventTypes.generalSignalItem("window_hidden_from_capture"))
        .contains(UUID.fromString("ca7a1060-0000-4000-8000-000000000401"));
    assertThat(ClientEventTypes.generalSignalItem("windows_session_switched"))
        .isEqualTo(ClientEventTypes.generalSignalItem("windows_session_locked"));
    assertThat(ClientEventTypes.isGeneralSignal("process_started")).isFalse();
    assertThat(ClientEventTypes.generalSignalItem("process_started")).isEmpty();
  }
}
