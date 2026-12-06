package br.edu.argos.participation.usecases;

import br.edu.argos.auth.api.ProofTokenIssuer;
import br.edu.argos.auth.api.ProofTokenRequest;
import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.participation.api.ChaveHmacEntregue;
import br.edu.argos.participation.api.ParticipanteReconectado;
import br.edu.argos.participation.api.SequenciaRegredida;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.HmacKeyDerivation;
import br.edu.argos.participation.domain.OpenConnections;
import br.edu.argos.participation.domain.Participation;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.domain.exceptions.NotParticipationOwnerException;
import br.edu.argos.participation.domain.exceptions.ParticipationConflictException;
import br.edu.argos.participation.domain.exceptions.ParticipationNotFoundException;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.api.MonitoringState;
import br.edu.argos.sessions.api.SessionMonitoring;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sinal de presença da conexão (RNF-31, RF-25; SPEC-014, seções 7.2 e 7.3). Atualiza a presença e
 * devolve o estado vigente; com monitoramento autorizado (sessão em andamento, participação
 * aprovada, conexão aberta; RN-06, RN-07), entrega a blacklist assinada quando a versão do cliente
 * é outra, o token da prova e, se o cliente não tiver, uma chave HMAC nova (PT-PD-06). Guarda a
 * última sequência informada e sinaliza o recuo dela (CT-097; SPEC-015, seção 7.9, Q-10). A conexão
 * que aguarda a troca de computador não recebe credenciais e vê a participação como pendente, e a
 * volta de uma conexão com a outra dando sinal gera a conexão simultânea (SPEC-028, seções 7.6 e
 * 7.7).
 */
@Service
public class HeartbeatUseCase {

  static final String REPLACED =
      "A conexão foi substituída por outra do mesmo participante; use a conexão mais recente.";

  /** O token da prova vale até 10 min depois do horário-limite vigente (PT-PD-02, RN-18). */
  static final Duration PROOF_TOKEN_GRACE = Duration.ofMinutes(10);

  private final ParticipationStore store;
  private final SessionMonitoring sessions;
  private final UserDirectory users;
  private final ProofTokenIssuer proofTokens;
  private final HmacKeyDerivation hmacKeys;
  private final SimultaneousConnections simultaneous;
  private final ApplicationEventPublisher events;

  HeartbeatUseCase(
      ParticipationStore store,
      SessionMonitoring sessions,
      UserDirectory users,
      ProofTokenIssuer proofTokens,
      HmacKeyDerivation hmacKeys,
      SimultaneousConnections simultaneous,
      ApplicationEventPublisher events) {
    this.store = store;
    this.sessions = sessions;
    this.users = users;
    this.proofTokens = proofTokens;
    this.hmacKeys = hmacKeys;
    this.simultaneous = simultaneous;
    this.events = events;
  }

  @Transactional
  public HeartbeatResult execute(UUID connectionId, HeartbeatCommand command) {
    var now = ParticipationClock.now();
    var connection =
        store
            .findConnectionForUpdate(connectionId)
            .orElseThrow(ParticipationNotFoundException::new);
    var participation =
        store.find(connection.participationId()).orElseThrow(ParticipationNotFoundException::new);
    var participant = users.findCurrentUser().orElseThrow(NotParticipationOwnerException::new);
    if (!participation.participantId().equals(participant.id())) {
      throw new NotParticipationOwnerException();
    }
    if (ConnectionHistory.isReplaced(store, connection)) {
      throw new ParticipationConflictException(REPLACED);
    }
    var session =
        sessions
            .findMonitoringState(participation.sessionId())
            .orElseThrow(ParticipationNotFoundException::new);
    var open =
        connection.isOpen() && participation.status() == ParticipationStatus.APPROVED
            ? OpenConnections.of(participation, store.findOpenConnections(participation.id()))
            : OpenConnections.of(participation, List.of());
    var awaiting = open.isAwaiting(connection.id());

    if (connection.isOpen()) {
      if (connection.regressesTo(command.lastSequence())) {
        events.publishEvent(
            new SequenciaRegredida(
                participation.id(),
                participation.sessionId(),
                connection.id(),
                connection.lastSequence(),
                command.lastSequence(),
                now));
      }
      var seen = connection.seen(now).reportSequence(command.lastSequence());
      store.saveConnection(seen);
      // A conexão que aguarda a troca não é monitorada: sem desconexão nem volta (Q-05).
      if (connection.isOffline() && !awaiting) {
        events.publishEvent(
            new ParticipanteReconectado(
                participation.id(),
                participation.sessionId(),
                participation.participantId(),
                connection.id(),
                now));
      }
      // Voltou a dar sinal com a outra conexão da participação dando sinal (CT-052; Q-06).
      if (!connection.givesSignal(now)) {
        open.otherThan(connection.id())
            .ifPresent(other -> simultaneous.check(participation, seen, other, now));
      }
    }

    // A conexão que aguarda vê a participação como pendente (SPEC-028, seção 7.4, P-02 opção a).
    var reportedStatus = awaiting ? ParticipationStatus.PENDING : participation.status();
    if (awaiting || !isAuthorized(session, participation, connection)) {
      return new HeartbeatResult(
          session.state(),
          reportedStatus,
          session.deadline(),
          now,
          session.blacklistVersion(),
          null,
          null,
          null);
    }
    var blacklist =
        command.blacklistVersion() == session.blacklistVersion()
            ? null
            : sessions.findSignedBlacklist(session.sessionId()).orElseThrow();
    var proofToken =
        proofTokens.issue(
            new ProofTokenRequest(
                session.sessionId(),
                participation.id(),
                connection.id(),
                now,
                session.deadline().plus(PROOF_TOKEN_GRACE)));
    var hmacKey =
        command.hasCredentials()
            ? null
            : deliverHmacKey(participation, connection, command.lastSequence(), now);
    return new HeartbeatResult(
        session.state(),
        participation.status(),
        session.deadline(),
        now,
        session.blacklistVersion(),
        blacklist,
        proofToken,
        hmacKey);
  }

  /** O monitoramento só ocorre com a sessão em andamento e a participação aprovada (RN-06). */
  private static boolean isAuthorized(
      MonitoringState session, Participation participation, Connection connection) {
    return session.isInProgress()
        && participation.status() == ParticipationStatus.APPROVED
        && connection.isOpen();
  }

  /** Cada entrega é uma chave nova e um {@code hmac_key_reissued} (PT-PD-06; P-01, Q-12). */
  private String deliverHmacKey(
      Participation participation, Connection connection, long lastSequence, Instant now) {
    var deliveryId = UUID.randomUUID();
    var key = hmacKeys.keyFor(connection.id(), deliveryId);
    events.publishEvent(
        new ChaveHmacEntregue(
            participation.id(),
            participation.sessionId(),
            connection.id(),
            deliveryId,
            lastSequence + 1,
            now));
    return Base64.getEncoder().encodeToString(key);
  }
}
