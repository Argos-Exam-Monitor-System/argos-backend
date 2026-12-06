package br.edu.argos.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserProfile;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.participation.domain.Computer;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.ConnectionStatus;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.domain.SessionStatus;
import br.edu.argos.sessions.ports.SessionStore;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Participações de exemplo nos mocks de {@link WithoutDatabase}, na sessão de exemplo do professor
 * A ({@link ExampleSessions}). A participação da T05 está pendente, então aprovar e recusar são
 * aceitos; a de {@link #APPROVED} está aprovada e pertence ao usuário atual dos mocks, então a
 * saída é aceita; a de {@link #EVENTS_PARTICIPATION} está aprovada numa sessão em andamento, então
 * o lote de eventos é aceito; a de {@link #SWITCH} tem uma conexão que aguarda a troca de
 * computador, então a autorização é aceita. O código de exemplo encontra a sessão. As regras da
 * participação são verificadas com PostgreSQL em {@code ParticipationApiIntegrationTest}
 * (SPEC-013).
 */
public final class ExampleParticipations {

  /** Participação aprovada usada na rota de saída ({@link ExampleRequests#path}). */
  public static final UUID APPROVED = UUID.fromString("5a8f0c2e-1b3d-4e5f-8a9b-0c1d2e3f4a6c");

  /** Conexão da participação aprovada, usada no heartbeat ({@link ExampleRequests#path}). */
  public static final UUID APPROVED_CONNECTION =
      UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e6a");

  /** Sessão em andamento, iniciada há 1 h, só para o lote de eventos (SPEC-015). */
  public static final UUID STARTED_SESSION =
      UUID.fromString("9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b7c");

  /** Participação aprovada na sessão em andamento, do usuário atual dos mocks. */
  public static final UUID EVENTS_PARTICIPATION =
      UUID.fromString("5a8f0c2e-1b3d-4e5f-8a9b-0c1d2e3f4a7d");

  /**
   * Conexão aberta da participação aprovada na sessão em andamento, usada no lote de eventos
   * ({@link ExampleRequests#path}): o envio exige o dono da conexão, participação aprovada e sessão
   * iniciada (SPEC-015).
   */
  public static final UUID EVENTS_CONNECTION =
      UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e7b");

  /** Participação aprovada com uma conexão que aguarda a troca de computador (SPEC-028). */
  public static final UUID SWITCH = UUID.fromString("5a8f0c2e-1b3d-4e5f-8a9b-0c1d2e3f4a8e");

  /** Conexão que aguarda a autorização da troca, usada na rota {@code authorize}. */
  public static final UUID SWITCH_CONNECTION =
      UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e8c");

  private ExampleParticipations() {}

  /** Configura os mocks; chamadas que o teste não faz não geram erro. */
  public static void stub(ParticipationStore store, SessionStore sessions, UserDirectory users) {
    var now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    var pending =
        new Participation(
            ExampleValues.PARTICIPATION,
            ExampleValues.SESSION,
            ExampleValues.PARTICIPANT,
            ParticipationStatus.PENDING,
            now,
            false,
            null,
            null,
            now,
            null);
    var approved =
        new Participation(
            APPROVED,
            ExampleValues.SESSION,
            ExampleSessions.TEACHER.id(),
            ParticipationStatus.APPROVED,
            now,
            false,
            ExampleSessions.TEACHER.id(),
            now,
            now,
            null);
    var computer =
        new Computer(
            ExampleValues.COMPUTER, ExampleValues.COMPUTER_ID_HASH, ExampleValues.HOSTNAME, now);
    var connection =
        new Connection(
            ExampleValues.CONNECTION,
            ExampleValues.PARTICIPATION,
            computer.id(),
            "Windows 11",
            "aluno.exemplo",
            true,
            "{}",
            ConnectionStatus.ONLINE,
            null,
            now,
            now,
            0,
            null);

    var approvedConnection =
        new Connection(
            APPROVED_CONNECTION,
            APPROVED,
            computer.id(),
            "Windows 11",
            "aluno.exemplo",
            false,
            "{}",
            ConnectionStatus.ONLINE,
            null,
            now,
            now,
            0,
            null);
    lenient()
        .when(store.findConnectionForUpdate(APPROVED_CONNECTION))
        .thenReturn(Optional.of(approvedConnection));
    lenient()
        .when(store.findConnection(APPROVED_CONNECTION))
        .thenReturn(Optional.of(approvedConnection));

    var startedSession =
        new Session(
            STARTED_SESSION,
            ExampleSessions.TEACHER.id(),
            ExampleValues.PRESET,
            ExampleValues.SESSION_TITLE,
            ExampleValues.CLASS_GROUP,
            null,
            SessionStatus.IN_PROGRESS,
            now.plus(Duration.ofHours(1)),
            null,
            "0".repeat(64),
            now.minus(Duration.ofHours(1)),
            1,
            now.minus(Duration.ofHours(2)),
            now.minus(Duration.ofHours(1)),
            null);
    lenient().when(sessions.find(STARTED_SESSION)).thenReturn(Optional.of(startedSession));
    var eventsParticipation =
        new Participation(
            EVENTS_PARTICIPATION,
            STARTED_SESSION,
            ExampleSessions.TEACHER.id(),
            ParticipationStatus.APPROVED,
            now,
            false,
            ExampleSessions.TEACHER.id(),
            now,
            now,
            null);
    var eventsConnection =
        new Connection(
            EVENTS_CONNECTION,
            EVENTS_PARTICIPATION,
            computer.id(),
            "Windows 11",
            "aluno.exemplo",
            false,
            "{}",
            ConnectionStatus.ONLINE,
            null,
            now,
            now,
            0,
            null);
    lenient()
        .when(store.findConnection(ExampleValues.CONNECTION))
        .thenReturn(Optional.of(connection));
    lenient()
        .when(store.findConnection(EVENTS_CONNECTION))
        .thenReturn(Optional.of(eventsConnection));

    var switching =
        new Participation(
            SWITCH,
            ExampleValues.SESSION,
            ExampleValues.PARTICIPANT,
            ParticipationStatus.APPROVED,
            now,
            false,
            ExampleSessions.TEACHER.id(),
            now,
            now,
            null);
    var switchActive =
        new Connection(
            UUID.fromString("7b1d3c5e-2f4a-4b6c-9d8e-0a1b2c3d4e8b"),
            SWITCH,
            computer.id(),
            "Windows 11",
            "aluno.exemplo",
            false,
            "{}",
            ConnectionStatus.ONLINE,
            null,
            now.minusSeconds(60),
            now,
            0,
            null);
    var switchAwaiting =
        new Connection(
            SWITCH_CONNECTION,
            SWITCH,
            computer.id(),
            "Windows 11",
            "aluno.exemplo",
            false,
            "{}",
            ConnectionStatus.ONLINE,
            null,
            now,
            now,
            0,
            null);
    for (var switchConnection : List.of(switchActive, switchAwaiting)) {
      lenient()
          .when(store.findConnection(switchConnection.id()))
          .thenReturn(Optional.of(switchConnection));
      lenient()
          .when(store.findConnectionForUpdate(switchConnection.id()))
          .thenReturn(Optional.of(switchConnection));
    }

    for (var participation : List.of(pending, approved, eventsParticipation, switching)) {
      lenient().when(store.find(participation.id())).thenReturn(Optional.of(participation));
      lenient()
          .when(store.findForUpdate(participation.id()))
          .thenReturn(Optional.of(participation));
    }
    lenient().when(store.findBySession(ExampleValues.SESSION)).thenReturn(List.of(pending));
    lenient().when(store.findOpenConnections(any())).thenReturn(List.of(connection));
    lenient().when(store.findConnections(any())).thenReturn(List.of(connection));
    lenient()
        .when(store.findOpenConnections(SWITCH))
        .thenReturn(List.of(switchActive, switchAwaiting));
    lenient().when(store.findComputers(any())).thenReturn(Map.of(computer.id(), computer));
    lenient().when(store.lockOrCreate(any())).thenAnswer(invocation -> invocation.getArgument(0));
    lenient()
        .when(store.identifyComputer(any()))
        .thenAnswer(invocation -> invocation.getArgument(0));
    lenient()
        .when(sessions.findOpenByCodeHash(any()))
        .thenReturn(Optional.of(ExampleValues.SESSION));
    lenient().when(users.registerCurrentUser()).thenReturn(Optional.of(ExampleSessions.TEACHER));
    lenient()
        .when(users.findProfilesByIds(any()))
        .thenAnswer(
            invocation ->
                invocation.<Collection<UUID>>getArgument(0).stream()
                    .map(
                        id ->
                            new UserProfile(
                                id, ExampleValues.REGISTRATION, ExampleValues.PARTICIPANT_NAME))
                    .collect(Collectors.toMap(UserProfile::id, Function.identity())));
  }
}
