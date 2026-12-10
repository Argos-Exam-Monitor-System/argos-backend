package br.edu.argos.sessions.usecases;

import br.edu.argos.auth.api.ApiSigner;
import br.edu.argos.sessions.api.MonitoringState;
import br.edu.argos.sessions.api.SessionBlacklist;
import br.edu.argos.sessions.api.SessionMonitoring;
import br.edu.argos.sessions.api.SignedBlacklist;
import br.edu.argos.sessions.domain.Session;
import br.edu.argos.sessions.ports.SessionStore;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sessão para o heartbeat e a detecção de presença, assinatura da blacklist na primeira entrega
 * (SPEC-014, seções 7.1 e 7.4) e versões da blacklist para a reaplicação (SPEC-015, seção 7.10).
 */
@Service
class SessionMonitoringService implements SessionMonitoring {

  private final SessionStore sessions;
  private final ApiSigner signer;

  SessionMonitoringService(SessionStore sessions, ApiSigner signer) {
    this.sessions = sessions;
    this.signer = signer;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<MonitoringState> findMonitoringState(UUID sessionId) {
    return sessions.find(sessionId).map(SessionMonitoringService::state);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Optional<Instant> lockSessionEnd(UUID sessionId) {
    return sessions.lockEnd(sessionId);
  }

  @Override
  @Transactional(readOnly = true)
  public List<MonitoringState> findInProgressSessions() {
    return sessions.findInProgress().stream().map(SessionMonitoringService::state).toList();
  }

  @Override
  @Transactional
  public Optional<SignedBlacklist> findSignedBlacklist(UUID sessionId) {
    return sessions.find(sessionId).map(this::signedBlacklist);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<SessionBlacklist> findBlacklistVersion(UUID sessionId, int version) {
    return sessions
        .findBlacklistVersion(sessionId, version)
        .map(BlacklistCanonicalForm::of)
        .map(canonical -> new SessionBlacklist(version, canonical.itemsJson()));
  }

  private SignedBlacklist signedBlacklist(Session session) {
    var version =
        sessions
            .findBlacklistVersion(session.id(), session.blacklistVersion())
            .orElseThrow(() -> new IllegalStateException("Versão vigente da blacklist ausente."));
    var canonical = BlacklistCanonicalForm.of(version);
    var bytes = canonical.signedBytes();
    var signature = version.signature();
    // Vazia até a primeira entrega (SPEC-011, P-01); de outra chave quando a chave mudou (Q-09).
    if (!signer.verify(bytes, signature)) {
      signature = signer.sign(bytes).value();
      sessions.saveBlacklistSignature(version.id(), signature);
    }
    return new SignedBlacklist(version.version(), canonical.itemsJson(), signature, signer.kid());
  }

  private static MonitoringState state(Session session) {
    return new MonitoringState(
        session.id(),
        SessionDirectoryService.state(session.status()),
        session.deadline(),
        session.startedAt(),
        session.endedAt(),
        session.blacklistVersion());
  }
}
