package br.edu.argos.sessions.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.sessions.api.SessionClosure;
import br.edu.argos.sessions.domain.exceptions.DeadlineOutOfRangeException;
import br.edu.argos.sessions.domain.exceptions.SessionConflictException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Estados, limite de 4 h e versões da blacklist da sessão (SPEC-011, seções 7.4 a 7.6). */
class SessionTest {

  private static final Instant NOW = Instant.parse("2026-12-04T13:00:00Z");
  private static final UUID TEACHER = UUID.randomUUID();
  private static final UUID PRESET = UUID.randomUUID();

  private static Session created(Duration untilDeadline) {
    var draft = new SessionDraft("Prova", "INF3A", null, NOW.plus(untilDeadline), PRESET);
    return Session.create(TEACHER, draft, "hash", NOW);
  }

  @Test
  void createsInTheCreatedStateWithVersionOne() {
    var session = created(Duration.ofHours(2));

    assertThat(session.status()).isEqualTo(SessionStatus.CREATED);
    assertThat(session.blacklistVersion()).isEqualTo(1);
    assertThat(session.codeGeneratedAt()).isEqualTo(NOW);
    assertThat(session.closure()).isNull();
  }

  @Test
  void acceptsTheDeadlineUpToFourHoursAndRejectsPastOrLater() {
    assertThat(created(Duration.ofHours(4)).deadline()).isEqualTo(NOW.plus(Duration.ofHours(4)));
    assertThatThrownBy(() -> created(Duration.ofHours(4).plusSeconds(1)))
        .isInstanceOf(DeadlineOutOfRangeException.class)
        .hasMessage(DeadlineOutOfRangeException.TOO_LATE);
    assertThatThrownBy(() -> created(Duration.ZERO))
        .isInstanceOf(DeadlineOutOfRangeException.class)
        .hasMessage(DeadlineOutOfRangeException.PAST);
  }

  @Test
  void countsTheLimitFromTheStartOnceStarted() {
    var started = created(Duration.ofHours(1)).start(NOW.plusSeconds(600));
    var later = NOW.plus(Duration.ofHours(1));

    var changed = started.changeDeadline(NOW.plusSeconds(600).plus(Duration.ofHours(4)), later);

    assertThat(changed.deadline()).isEqualTo(NOW.plusSeconds(600).plus(Duration.ofHours(4)));
    assertThatThrownBy(
            () -> started.changeDeadline(NOW.plusSeconds(601).plus(Duration.ofHours(4)), later))
        .isInstanceOf(DeadlineOutOfRangeException.class);
  }

  @Test
  void startsOnlyOnceAndNotAfterTheDeadline() {
    var session = created(Duration.ofHours(1));
    var started = session.start(NOW);

    assertThat(started.status()).isEqualTo(SessionStatus.IN_PROGRESS);
    assertThat(started.startedAt()).isEqualTo(NOW);
    assertThatThrownBy(() -> started.start(NOW)).isInstanceOf(SessionConflictException.class);
    assertThatThrownBy(() -> session.start(NOW.plus(Duration.ofHours(1))))
        .isInstanceOf(SessionConflictException.class);
  }

  @Test
  void endsByTheTeacherOrAtTheDeadline() {
    var started = created(Duration.ofHours(1)).start(NOW);

    var byTeacher = started.endByTeacher(NOW.plusSeconds(60));
    var atDeadline = started.endAtDeadline(NOW.plus(Duration.ofHours(2)));

    assertThat(byTeacher.closure()).isEqualTo(SessionClosure.TEACHER);
    assertThat(byTeacher.endedAt()).isEqualTo(NOW.plusSeconds(60));
    assertThat(atDeadline.closure()).isEqualTo(SessionClosure.DEADLINE);
    assertThat(atDeadline.endedAt()).isEqualTo(started.deadline());
    assertThatThrownBy(() -> started.endAtDeadline(NOW)).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> byTeacher.endByTeacher(NOW))
        .isInstanceOf(SessionConflictException.class);
    assertThatThrownBy(() -> byTeacher.withNewCode("outro", NOW))
        .isInstanceOf(SessionConflictException.class);
    assertThatThrownBy(() -> byTeacher.changeDeadline(NOW.plusSeconds(60), NOW))
        .isInstanceOf(SessionConflictException.class);
    assertThat(byTeacher.isExpired(NOW.plus(Duration.ofDays(1)))).isFalse();
  }

  @Test
  void changesThePresetOnlyBeforeTheStartWithANewVersion() {
    var session = created(Duration.ofHours(1));
    var other = UUID.randomUUID();

    var changed = session.changePreset(other);

    assertThat(changed.presetId()).isEqualTo(other);
    assertThat(changed.blacklistVersion()).isEqualTo(2);
    assertThat(changed.changePreset(PRESET).blacklistVersion()).isEqualTo(3);
    assertThatThrownBy(() -> session.start(NOW).changePreset(other))
        .isInstanceOf(SessionConflictException.class);
  }
}
