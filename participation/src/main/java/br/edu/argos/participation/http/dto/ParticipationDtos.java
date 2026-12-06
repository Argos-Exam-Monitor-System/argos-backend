package br.edu.argos.participation.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.participation.http.dto.EnrollmentDtos.InitialState;
import br.edu.argos.participation.http.dto.SharedSchemas.ConnectionStatus;
import br.edu.argos.participation.http.dto.SharedSchemas.ParticipantRef;
import br.edu.argos.participation.http.dto.SharedSchemas.ParticipationStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** DTOs de participação e conexão (T14 e T54). */
public final class ParticipationDtos {

  private ParticipationDtos() {}

  @Schema(
      description =
          "Participação de um participante na sessão, com participante, computador e situação"
              + " inicial (RF-20). Uma por participante e sessão (DER-004).")
  public record Participation(
      @Schema(example = Examples.PARTICIPATION_ID, requiredMode = REQUIRED) UUID id,
      @JsonProperty("session_id") @Schema(example = Examples.SESSION_ID, requiredMode = REQUIRED)
          UUID sessionId,
      @Schema(requiredMode = REQUIRED) ParticipantRef participant,
      @Schema(
              description = "Estado da participação.",
              example = "approved",
              requiredMode = REQUIRED)
          ParticipationStatus status,
      @JsonProperty("late_entry")
          @Schema(
              description = "Ingresso depois do início, aprovado pelo professor (RN-22).",
              example = "false",
              requiredMode = REQUIRED)
          boolean lateEntry,
      @JsonProperty("notice_accepted_at")
          @Schema(example = Examples.NOTICE_ACCEPTED_AT, requiredMode = REQUIRED)
          Instant noticeAcceptedAt,
      @JsonProperty("requested_at")
          @Schema(example = Examples.REQUESTED_AT, requiredMode = REQUIRED)
          Instant requestedAt,
      @JsonProperty("verified_by")
          @Schema(description = "Professor que aprovou ou recusou.", example = Examples.TEACHER_ID)
          UUID verifiedBy,
      @JsonProperty("verified_at") @Schema(example = Examples.APPROVED_AT) Instant verifiedAt,
      @Schema(
              description = "Conexões; mais de uma após troca de computador (RF-23).",
              requiredMode = REQUIRED)
          List<ParticipationConnection> connections) {

    public Participation {
      connections =
          connections == null ? null : Collections.unmodifiableList(new ArrayList<>(connections));
    }
  }

  @Schema(name = "Connection", description = "Conexão de um computador à participação.")
  public record ParticipationConnection(
      @Schema(example = Examples.CONNECTION_ID, requiredMode = REQUIRED) UUID id,
      @Schema(requiredMode = REQUIRED) ComputerRef computer,
      @Schema(example = "Windows 11 Pro 23H2", requiredMode = REQUIRED) String os,
      @JsonProperty("windows_user")
          @Schema(example = Examples.REGISTRATION, requiredMode = REQUIRED)
          String windowsUser,
      @JsonProperty("windows_user_mismatch")
          @Schema(
              description = "Usuário do Windows diferente da matrícula do SUAP (RN-05A).",
              example = "false",
              requiredMode = REQUIRED)
          boolean windowsUserMismatch,
      @Schema(example = "online", requiredMode = REQUIRED) ConnectionStatus status,
      @JsonProperty("joined_at") @Schema(example = Examples.REQUESTED_AT, requiredMode = REQUIRED)
          Instant joinedAt,
      @JsonProperty("last_seen_at") @Schema(example = Examples.SERVER_TIME) Instant lastSeenAt,
      @JsonProperty("last_sequence")
          @Schema(description = "Última sequência aceita.", example = "42", requiredMode = REQUIRED)
          long lastSequence,
      @JsonProperty("swap_authorized_by")
          @Schema(
              description =
                  "Professor que autorizou a troca de computador para esta conexão (API-Q-04).")
          UUID swapAuthorizedBy,
      @JsonProperty("awaiting_authorization")
          @Schema(
              description =
                  "A conexão é de outro computador e aguarda a autorização da troca pelo"
                      + " professor, em `POST /participations/{id}/connections/{connectionId}"
                      + "/authorize` (API-Q-04, RN-22). Enquanto aguarda, não é monitorada.",
              example = "false",
              requiredMode = REQUIRED)
          boolean awaitingAuthorization,
      @JsonProperty("initial_state") InitialState initialState) {}

  @Schema(description = "Computador do laboratório.")
  public record ComputerRef(
      @Schema(example = Examples.COMPUTER_ID, requiredMode = REQUIRED) UUID id,
      @Schema(example = Examples.HOSTNAME, requiredMode = REQUIRED) String hostname) {}
}
