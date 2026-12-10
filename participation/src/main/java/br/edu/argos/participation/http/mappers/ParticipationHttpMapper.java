package br.edu.argos.participation.http.mappers;

import br.edu.argos.participation.domain.ConnectionStatus;
import br.edu.argos.participation.domain.EnvironmentReport;
import br.edu.argos.participation.domain.ParticipationStatus;
import br.edu.argos.participation.http.dto.EnrollmentDtos.EnrollmentRequest;
import br.edu.argos.participation.http.dto.EnrollmentDtos.EnrollmentResponse;
import br.edu.argos.participation.http.dto.EnrollmentDtos.InitialState;
import br.edu.argos.participation.http.dto.ParticipationDtos.ComputerRef;
import br.edu.argos.participation.http.dto.ParticipationDtos.Participation;
import br.edu.argos.participation.http.dto.ParticipationDtos.ParticipationConnection;
import br.edu.argos.participation.http.dto.SharedSchemas;
import br.edu.argos.participation.http.dto.SharedSchemas.ParticipantRef;
import br.edu.argos.participation.usecases.ConnectionDetails;
import br.edu.argos.participation.usecases.EnrollmentCommand;
import br.edu.argos.participation.usecases.EnrollmentResult;
import br.edu.argos.participation.usecases.ParticipationDetails;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Conversão entre os DTOs do contrato e os casos de uso. A situação inicial é gravada como o JSON
 * do contrato (RF-19; SPEC-013, Q-13).
 */
@Component
public class ParticipationHttpMapper {

  private final ObjectMapper json;

  ParticipationHttpMapper(ObjectMapper json) {
    this.json = json;
  }

  public EnrollmentCommand toCommand(EnrollmentRequest request) {
    return new EnrollmentCommand(
        request.code(),
        request.noticeAcceptedAt(),
        request.computerIdHash(),
        request.hostname(),
        new EnvironmentReport(
            request.os(), request.windowsUser(), json.writeValueAsString(request.initialState())));
  }

  public EnrollmentResponse toResponse(EnrollmentResult result) {
    return new EnrollmentResponse(
        result.participationId(), result.connectionId(), status(result.status()));
  }

  public Participation toResponse(ParticipationDetails details) {
    var participation = details.participation();
    var participant = details.participant();
    return new Participation(
        participation.id(),
        participation.sessionId(),
        new ParticipantRef(participant.id(), participant.registration(), participant.name()),
        status(participation.status()),
        participation.lateEntry(),
        participation.noticeAcceptedAt(),
        details.requestedAt(),
        participation.verifiedBy(),
        participation.verifiedAt(),
        details.connections().stream().map(this::toResponse).toList());
  }

  public ParticipationConnection toResponse(ConnectionDetails details) {
    var connection = details.connection();
    var computer = details.computer();
    return new ParticipationConnection(
        connection.id(),
        new ComputerRef(computer.id(), computer.hostname()),
        connection.os(),
        connection.windowsUser(),
        connection.windowsUserMismatch(),
        status(connection.status()),
        connection.joinedAt(),
        connection.lastSeenAt(),
        connection.lastSequence(),
        connection.swapAuthorizedBy(),
        details.awaitingAuthorization(),
        connection.initialState() == null
            ? null
            : json.readValue(connection.initialState(), InitialState.class));
  }

  public static SharedSchemas.ParticipationStatus status(ParticipationStatus status) {
    return switch (status) {
      case PENDING -> SharedSchemas.ParticipationStatus.pending;
      case APPROVED -> SharedSchemas.ParticipationStatus.approved;
      case REJECTED -> SharedSchemas.ParticipationStatus.rejected;
      case ENDED -> SharedSchemas.ParticipationStatus.ended;
    };
  }

  static SharedSchemas.ConnectionStatus status(ConnectionStatus status) {
    return switch (status) {
      case ONLINE -> SharedSchemas.ConnectionStatus.online;
      case OFFLINE -> SharedSchemas.ConnectionStatus.offline;
      case CLOSED -> SharedSchemas.ConnectionStatus.closed;
    };
  }
}
