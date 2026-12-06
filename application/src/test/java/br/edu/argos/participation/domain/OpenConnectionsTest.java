package br.edu.argos.participation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Conexão ativa e conexão que aguarda a troca (SPEC-028, seções 7.2, 7.5 e 7.7). */
class OpenConnectionsTest {

  private static final Instant NOW = Instant.parse("2026-12-06T13:00:00Z");
  private static final UUID PARTICIPATION = UUID.randomUUID();
  private static final UUID TEACHER = UUID.randomUUID();
  private static final EnvironmentReport REPORT =
      new EnvironmentReport("Windows 11 Pro 23H2", "20260000001", "{}");

  @Test
  void approvedParticipationHasActiveAndAwaiting() {
    var active = open(NOW);
    var awaiting = open(NOW.plusSeconds(30));
    var open = new OpenConnections(ParticipationStatus.APPROVED, List.of(active, awaiting));

    assertThat(open.active()).contains(active);
    assertThat(open.awaiting()).contains(awaiting);
    assertThat(open.isAwaiting(awaiting.id())).isTrue();
    assertThat(open.isAwaiting(active.id())).isFalse();
    assertThat(open.otherThan(active.id())).contains(awaiting);
    assertThat(open.otherThan(awaiting.id())).contains(active);
    assertThat(open.otherThan(UUID.randomUUID())).isEmpty();
  }

  @Test
  void singleOrPendingConnectionNeverAwaits() {
    var only = open(NOW);
    var approved = new OpenConnections(ParticipationStatus.APPROVED, List.of(only));
    var pending = new OpenConnections(ParticipationStatus.PENDING, List.of(only, open(NOW)));

    assertThat(approved.active()).contains(only);
    assertThat(approved.awaiting()).isEmpty();
    assertThat(approved.otherThan(only.id())).isEmpty();
    assertThat(pending.awaiting()).isEmpty();
    assertThat(new OpenConnections(ParticipationStatus.APPROVED, List.of()).active()).isEmpty();
  }

  @Test
  void onlyOpenConnections() {
    var closed = open(NOW).close(NOW);

    assertThatThrownBy(
            () -> new OpenConnections(ParticipationStatus.APPROVED, List.of(open(NOW), closed)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void authorizeSwapKeepsStateAndRefusesClosed() {
    var offline = open(NOW).disconnect();

    var authorized = offline.authorizeSwap(TEACHER);

    assertThat(authorized.swapAuthorizedBy()).isEqualTo(TEACHER);
    assertThat(authorized.status()).isEqualTo(ConnectionStatus.OFFLINE);
    assertThat(authorized.isOpen()).isTrue();
    assertThatThrownBy(() -> open(NOW).close(NOW).authorizeSwap(TEACHER))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void signalLastsFifteenSecondsFromTheLastHeartbeat() {
    var connection = open(NOW);

    assertThat(connection.givesSignal(NOW.plus(Duration.ofSeconds(15)))).isTrue();
    assertThat(connection.givesSignal(NOW.plus(Duration.ofMillis(15_001)))).isFalse();
    assertThat(connection.seen(NOW.plusSeconds(20)).givesSignal(NOW.plusSeconds(30))).isTrue();
    assertThat(connection.close(NOW).givesSignal(NOW)).isFalse();
  }

  @Test
  void markWindowsUserMismatchKeepsInitialState() {
    var marked = open(NOW).markWindowsUserMismatch("outro.usuario");

    assertThat(marked.windowsUser()).isEqualTo("outro.usuario");
    assertThat(marked.windowsUserMismatch()).isTrue();
    assertThat(marked.initialState()).isEqualTo("{}");
    assertThat(marked.joinedAt()).isEqualTo(NOW);
  }

  private static Connection open(Instant at) {
    return Connection.open(PARTICIPATION, UUID.randomUUID(), REPORT, false, at);
  }
}
