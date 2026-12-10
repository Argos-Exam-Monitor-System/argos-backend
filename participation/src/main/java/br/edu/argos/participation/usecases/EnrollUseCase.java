package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.AuthenticatedUser;
import br.edu.argos.auth.api.CurrentUser;
import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.api.IngressoSolicitado;
import br.edu.argos.participation.api.TrocaDeComputadorSolicitada;
import br.edu.argos.participation.api.UsuarioWindowsDivergente;
import br.edu.argos.participation.domain.Computer;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.OpenConnections;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.domain.WindowsUser;
import br.edu.argos.participation.domain.exceptions.InvalidAccessCodeException;
import br.edu.argos.participation.domain.exceptions.UnregisteredUserException;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.api.SessionAccessCodes;
import br.edu.argos.sessions.api.SessionDirectory;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pedido de ingresso (RF-02, RF-04 a RF-06, RF-18, RF-19; SPEC-013, seção 7.3). Cria a participação
 * pendente e a conexão do computador; depois de recusa ou saída, a mesma participação volta a
 * pendente (PT-PD-09, PT-PD-05). Na participação aprovada, volta à conexão ativa no mesmo
 * computador ou cria a conexão que aguarda a troca de computador (API-Q-04; SPEC-028, seção 7.3).
 */
@Service
public class EnrollUseCase {

  private final UserDirectory users;
  private final CurrentUser currentUser;
  private final SessionAccessCodes accessCodes;
  private final SessionDirectory sessions;
  private final ParticipationStore store;
  private final SimultaneousConnections simultaneous;
  private final ApplicationEventPublisher events;

  EnrollUseCase(
      UserDirectory users,
      CurrentUser currentUser,
      SessionAccessCodes accessCodes,
      SessionDirectory sessions,
      ParticipationStore store,
      SimultaneousConnections simultaneous,
      ApplicationEventPublisher events) {
    this.users = users;
    this.currentUser = currentUser;
    this.accessCodes = accessCodes;
    this.sessions = sessions;
    this.store = store;
    this.simultaneous = simultaneous;
    this.events = events;
  }

  @Transactional
  public EnrollmentResult execute(EnrollmentCommand command) {
    var now = ParticipationClock.now();
    var participant = users.registerCurrentUser().orElseThrow(UnregisteredUserException::new);
    // O código identifica a sessão; a identidade vem do token (RN-02).
    var session =
        accessCodes
            .findOpenSessionByCode(command.code())
            .flatMap(sessions::findSession)
            .filter(found -> !found.isFinished())
            .orElseThrow(InvalidAccessCodeException::new);
    var registration =
        currentUser.get().flatMap(AuthenticatedUser::registrationIfPresent).orElse(null);
    var mismatch = WindowsUser.differsFrom(command.environment().windowsUser(), registration);
    var computer =
        store.identifyComputer(
            Computer.identify(command.computerIdHash(), command.hostname(), now));

    var candidate =
        Participation.request(
            session.id(),
            participant.id(),
            command.noticeAcceptedAt(),
            session.isInProgress(),
            now);
    var current = store.lockOrCreate(candidate);
    var created = current.id().equals(candidate.id());
    if (!created && current.status() == ParticipationStatus.APPROVED) {
      var approved = current.requestAgain(command.noticeAcceptedAt(), session.isInProgress());
      store.save(approved);
      return enrollApproved(approved, computer, command, mismatch, now);
    }
    var reopened = !created && current.status() != ParticipationStatus.PENDING;
    var participation =
        created
            ? current
            : current.requestAgain(command.noticeAcceptedAt(), session.isInProgress());
    store.save(participation);

    var connection = connect(participation, computer, command, mismatch, now);

    events.publishEvent(
        new IngressoSolicitado(
            participation.id(),
            participation.sessionId(),
            participation.participantId(),
            connection.current().id(),
            computer.id(),
            connection.current().windowsUserMismatch(),
            participation.lateEntry(),
            reopened,
            now));
    if (connection.newMismatch()) {
      publishMismatch(participation, connection.current(), now);
    }
    return new EnrollmentResult(
        participation.id(), connection.current().id(), participation.status());
  }

  /**
   * Conexão do pedido (SPEC-013, Q-06 e Q-07): a repetição no mesmo computador atualiza a conexão
   * aberta; qualquer outro caso encerra as abertas e cria uma nova.
   */
  private ConnectionChange connect(
      Participation participation,
      Computer computer,
      EnrollmentCommand command,
      boolean mismatch,
      Instant now) {
    Connection same = null;
    for (var open : store.findOpenConnections(participation.id())) {
      if (same == null && open.computerId().equals(computer.id())) {
        same = open;
      } else {
        store.saveConnection(open.close(now));
      }
    }
    if (same != null) {
      var refreshed = same.refresh(command.environment(), mismatch, now);
      store.saveConnection(refreshed);
      return new ConnectionChange(refreshed, mismatch && !same.windowsUserMismatch());
    }
    var opened =
        Connection.open(participation.id(), computer.id(), command.environment(), mismatch, now);
    store.saveConnection(opened);
    return new ConnectionChange(opened, mismatch);
  }

  /**
   * Pedido de participação aprovada (API-Q-04; SPEC-028, seção 7.3, Q-01). No computador da conexão
   * ativa, volta à sessão sem nova aprovação (RF-22) e encerra a conexão que aguardava a troca; no
   * computador da conexão que aguarda, repete o pedido de troca; em outro, encerra a que aguardava
   * e cria a conexão nova, que aguarda a autorização do professor (RN-22). A conexão que aguarda
   * recebe {@code pending} (P-02 opção a).
   */
  private EnrollmentResult enrollApproved(
      Participation participation,
      Computer computer,
      EnrollmentCommand command,
      boolean mismatch,
      Instant now) {
    var open = OpenConnections.of(participation, store.findOpenConnections(participation.id()));
    var active =
        open.active()
            .orElseThrow(() -> new IllegalStateException("Participação aprovada sem conexão."));
    var awaiting = open.awaiting();

    if (active.computerId().equals(computer.id())) {
      awaiting.ifPresent(previous -> close(previous.id(), now));
      if (mismatch && !active.windowsUserMismatch()) {
        var marked =
            lockConnection(active.id())
                .markWindowsUserMismatch(command.environment().windowsUser());
        store.saveConnection(marked);
        publishMismatch(participation, marked, now);
      }
      return new EnrollmentResult(participation.id(), active.id(), ParticipationStatus.APPROVED);
    }

    Connection requested;
    boolean newMismatch;
    boolean arrived;
    if (awaiting.isPresent() && awaiting.get().computerId().equals(computer.id())) {
      var previous = lockConnection(awaiting.get().id());
      arrived = !previous.givesSignal(now);
      requested = previous.refresh(command.environment(), mismatch, now);
      newMismatch = mismatch && !previous.windowsUserMismatch();
    } else {
      awaiting.ifPresent(previous -> close(previous.id(), now));
      requested =
          Connection.open(participation.id(), computer.id(), command.environment(), mismatch, now);
      newMismatch = mismatch;
      arrived = true;
    }
    store.saveConnection(requested);

    events.publishEvent(
        new TrocaDeComputadorSolicitada(
            participation.id(),
            participation.sessionId(),
            participation.participantId(),
            requested.id(),
            computer.id(),
            now));
    if (newMismatch) {
      publishMismatch(participation, requested, now);
    }
    if (arrived) {
      simultaneous.check(participation, requested, active, now);
    }
    return new EnrollmentResult(participation.id(), requested.id(), ParticipationStatus.PENDING);
  }

  /** Conexão com bloqueio, para não cruzar com o heartbeat (SPEC-014, Q-06). */
  private Connection lockConnection(UUID connectionId) {
    return store
        .findConnectionForUpdate(connectionId)
        .orElseThrow(() -> new IllegalStateException("Conexão inexistente."));
  }

  private void close(UUID connectionId, Instant now) {
    store.saveConnection(lockConnection(connectionId).close(now));
  }

  private void publishMismatch(Participation participation, Connection connection, Instant now) {
    events.publishEvent(
        new UsuarioWindowsDivergente(
            participation.id(),
            participation.sessionId(),
            connection.id(),
            connection.windowsUser(),
            now));
  }

  /**
   * Conexão resultante do pedido.
   *
   * @param newMismatch a conexão passou a ser divergente agora: um alerta por conexão (Q-16)
   */
  private record ConnectionChange(Connection current, boolean newMismatch) {}
}
