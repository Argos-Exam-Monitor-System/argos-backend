package br.edu.argos.participation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.participation.domain.exceptions.ParticipationConflictException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Máquina de estados da participação (SPEC-013, seções 7.3 a 7.6 e 7.9). */
class ParticipationTest {

  private static final Instant NOW = Instant.parse("2026-12-04T13:00:00Z");
  private static final UUID TEACHER = UUID.randomUUID();

  @Test
  void requestStartsPending() {
    var participation = pending(true);

    assertThat(participation.status()).isEqualTo(ParticipationStatus.PENDING);
    assertThat(participation.lateEntry()).isTrue();
    assertThat(participation.verifiedBy()).isNull();
  }

  @Test
  void approveAndRejectOnlyFromPending() {
    var approved = pending(false).approve(TEACHER, NOW);
    var rejected = pending(false).reject(TEACHER, NOW);

    assertThat(approved.status()).isEqualTo(ParticipationStatus.APPROVED);
    assertThat(approved.verifiedBy()).isEqualTo(TEACHER);
    assertThat(approved.verifiedAt()).isEqualTo(NOW);
    assertThat(rejected.status()).isEqualTo(ParticipationStatus.REJECTED);
    assertThatThrownBy(() -> approved.approve(TEACHER, NOW))
        .isInstanceOf(ParticipationConflictException.class);
    assertThatThrownBy(() -> rejected.reject(TEACHER, NOW))
        .isInstanceOf(ParticipationConflictException.class);
  }

  @Test
  void requestAgainReopensRejectedAndEndedInTheSameParticipation() {
    var rejected = pending(false).reject(TEACHER, NOW);
    var ended = pending(false).approve(TEACHER, NOW).leave(NOW);
    var later = NOW.plusSeconds(60);

    for (var previous : new Participation[] {rejected, ended}) {
      var reopened = previous.requestAgain(later, true);
      assertThat(reopened.id()).isEqualTo(previous.id());
      assertThat(reopened.status()).isEqualTo(ParticipationStatus.PENDING);
      assertThat(reopened.verifiedBy()).isNull();
      assertThat(reopened.verifiedAt()).isNull();
      assertThat(reopened.endedAt()).isNull();
      assertThat(reopened.noticeAcceptedAt()).isEqualTo(later);
      assertThat(reopened.lateEntry()).isTrue();
      assertThat(reopened.createdAt()).isEqualTo(previous.createdAt());
    }
  }

  @Test
  void requestAgainKeepsPendingAndApproved() {
    var pending = pending(false);
    var approved = pending.approve(TEACHER, NOW);

    assertThat(pending.requestAgain(NOW.plusSeconds(5), false).status())
        .isEqualTo(ParticipationStatus.PENDING);
    // Volta no mesmo computador ou pedido de troca (SPEC-028, Q-02): só o aceite muda.
    var again = approved.requestAgain(NOW.plusSeconds(9), true);
    assertThat(again.status()).isEqualTo(ParticipationStatus.APPROVED);
    assertThat(again.noticeAcceptedAt()).isEqualTo(NOW.plusSeconds(9));
    assertThat(again.lateEntry()).isFalse();
    assertThat(again.verifiedBy()).isEqualTo(TEACHER);
    assertThat(again.verifiedAt()).isEqualTo(NOW);
  }

  @Test
  void leaveOnlyWhenApproved() {
    var left = pending(false).approve(TEACHER, NOW).leave(NOW);

    assertThat(left.status()).isEqualTo(ParticipationStatus.ENDED);
    assertThat(left.endedAt()).isEqualTo(NOW);
    assertThatThrownBy(() -> pending(false).leave(NOW))
        .isInstanceOf(ParticipationConflictException.class);
    assertThatThrownBy(() -> left.leave(NOW)).isInstanceOf(ParticipationConflictException.class);
  }

  @Test
  void sessionEndClosesOnlyOpenParticipations() {
    var end = NOW.plusSeconds(3600);
    var rejected = pending(false).reject(TEACHER, NOW);

    assertThat(pending(false).endWithSession(end).status()).isEqualTo(ParticipationStatus.ENDED);
    assertThat(pending(false).approve(TEACHER, NOW).endWithSession(end).endedAt()).isEqualTo(end);
    assertThat(rejected.endWithSession(end)).isSameAs(rejected);
  }

  private static Participation pending(boolean lateEntry) {
    return Participation.request(UUID.randomUUID(), UUID.randomUUID(), NOW, lateEntry, NOW);
  }
}
