package br.edu.argos.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.domain.SessionStatus;
import br.edu.argos.sessions.ports.SessionPage;
import br.edu.argos.sessions.ports.SessionStore;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Sessão de exemplo da T05 nos mocks de {@link WithoutDatabase}: pertence ao professor A, está no
 * estado criada e vence daqui a 1 h, então todas as operações de condução são aceitas. As regras da
 * sessão são verificadas com PostgreSQL em {@code SessionsApiIntegrationTest} (SPEC-011).
 */
public final class ExampleSessions {

  public static final UserSummary TEACHER =
      new UserSummary(ExampleValues.TEACHER, ExampleValues.TEACHER_NAME);

  private ExampleSessions() {}

  public static Session session() {
    var now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    return new Session(
        ExampleValues.SESSION,
        TEACHER.id(),
        ExampleValues.PRESET,
        ExampleValues.SESSION_TITLE,
        ExampleValues.CLASS_GROUP,
        null,
        SessionStatus.CREATED,
        now.plus(Duration.ofHours(1)),
        null,
        "0".repeat(64),
        now,
        1,
        now,
        null,
        null);
  }

  /** Configura os mocks; chamadas que o teste não faz não geram erro. */
  public static void stub(SessionStore sessions, UserDirectory users) {
    var session = session();
    lenient().when(sessions.find(ExampleValues.SESSION)).thenReturn(Optional.of(session));
    lenient().when(sessions.findForUpdate(ExampleValues.SESSION)).thenReturn(Optional.of(session));
    lenient()
        .when(sessions.findByTeacher(any(), any(), anyInt(), anyInt()))
        .thenReturn(new SessionPage(List.of(session), 0, 50, 1, 1));
    lenient()
        .when(sessions.findAll(any(), anyInt(), anyInt()))
        .thenReturn(new SessionPage(List.of(session), 0, 50, 1, 1));
    lenient().when(users.findSubject(TEACHER.id())).thenReturn(Optional.of(TestUsers.PROFESSOR_A));
    lenient().when(users.findCurrentUser()).thenReturn(Optional.of(TEACHER));
  }
}
