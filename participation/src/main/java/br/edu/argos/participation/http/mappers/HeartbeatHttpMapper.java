package br.edu.argos.participation.http.mappers;

import br.edu.argos.participation.http.dto.HeartbeatDtos.HeartbeatRequest;
import br.edu.argos.participation.http.dto.HeartbeatDtos.HeartbeatResponse;
import br.edu.argos.participation.http.dto.HeartbeatDtos.SignedBlacklist;
import br.edu.argos.participation.http.dto.SharedSchemas;
import br.edu.argos.participation.usecases.HeartbeatCommand;
import br.edu.argos.participation.usecases.HeartbeatResult;
import br.edu.argos.sessions.api.SessionState;

/** Conversão entre os DTOs do heartbeat e o caso de uso (SPEC-014, seção 7.3). */
public final class HeartbeatHttpMapper {

  private HeartbeatHttpMapper() {}

  public static HeartbeatCommand toCommand(HeartbeatRequest request) {
    return new HeartbeatCommand(
        request.lastSequence(), request.blacklistVersion(), request.hasCredentials());
  }

  public static HeartbeatResponse toResponse(HeartbeatResult result) {
    var blacklist = result.blacklist();
    return new HeartbeatResponse(
        status(result.sessionState()),
        ParticipationHttpMapper.status(result.participationStatus()),
        result.deadline(),
        result.serverTime(),
        result.blacklistVersion(),
        blacklist == null
            ? null
            : new SignedBlacklist(
                blacklist.version(), blacklist.itemsJson(), blacklist.signature(), blacklist.kid()),
        result.proofToken(),
        result.hmacKey());
  }

  static SharedSchemas.SessionStatus status(SessionState state) {
    return switch (state) {
      case CREATED -> SharedSchemas.SessionStatus.created;
      case IN_PROGRESS -> SharedSchemas.SessionStatus.in_progress;
      case FINISHED -> SharedSchemas.SessionStatus.finished;
    };
  }
}
