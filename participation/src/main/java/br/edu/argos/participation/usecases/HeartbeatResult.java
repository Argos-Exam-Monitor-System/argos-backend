package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.sessions.api.SessionState;
import br.edu.argos.sessions.api.SignedBlacklist;
import java.time.Instant;
import java.util.Objects;

/**
 * Resposta do heartbeat (SPEC-014, seção 7.3). {@code blacklist}, {@code proofToken} e {@code
 * hmacKey} são vazios quando não se aplicam.
 *
 * @param hmacKey chave HMAC em base64, só na entrega
 */
public record HeartbeatResult(
    SessionState sessionState,
    ParticipationStatus participationStatus,
    Instant deadline,
    Instant serverTime,
    int blacklistVersion,
    SignedBlacklist blacklist,
    String proofToken,
    String hmacKey) {

  public HeartbeatResult {
    Objects.requireNonNull(sessionState, "sessionState");
    Objects.requireNonNull(participationStatus, "participationStatus");
    Objects.requireNonNull(deadline, "deadline");
    Objects.requireNonNull(serverTime, "serverTime");
  }

  /** A chave HMAC nunca aparece em log nem em {@code toString}. */
  @Override
  public String toString() {
    return "HeartbeatResult[sessionState="
        + sessionState
        + ", participationStatus="
        + participationStatus
        + ", blacklistVersion="
        + blacklistVersion
        + "]";
  }
}
