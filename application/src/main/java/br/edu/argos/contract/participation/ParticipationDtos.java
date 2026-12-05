package br.edu.argos.contract.participation;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.ContractEnums.ConnectionStatus;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.contract.enrollment.EnrollmentDtos.InitialState;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/**
 * DTOs da conexão do exemplo da troca de computador (T54). Iguais aos do módulo {@code
 * participation} (SPEC-013), para que o schema publicado seja o mesmo.
 */
public final class ParticipationDtos {

  private ParticipationDtos() {}

  @Schema(name = "Connection", description = "Conexão de um computador à participação.")
  public record ParticipationConnection(
      @Schema(example = ExampleValues.CONNECTION_ID, requiredMode = REQUIRED) UUID id,
      @Schema(requiredMode = REQUIRED) ComputerRef computer,
      @Schema(example = "Windows 11 Pro 23H2", requiredMode = REQUIRED) String os,
      @JsonProperty("windows_user")
          @Schema(example = ExampleValues.REGISTRATION, requiredMode = REQUIRED)
          String windowsUser,
      @JsonProperty("windows_user_mismatch")
          @Schema(
              description = "Usuário do Windows diferente da matrícula do SUAP (RN-05A).",
              example = "false",
              requiredMode = REQUIRED)
          boolean windowsUserMismatch,
      @Schema(example = "online", requiredMode = REQUIRED) ConnectionStatus status,
      @JsonProperty("joined_at")
          @Schema(example = ExampleValues.REQUESTED_AT, requiredMode = REQUIRED)
          Instant joinedAt,
      @JsonProperty("last_seen_at") @Schema(example = ExampleValues.SERVER_TIME) Instant lastSeenAt,
      @JsonProperty("last_sequence")
          @Schema(description = "Última sequência aceita.", example = "42", requiredMode = REQUIRED)
          long lastSequence,
      @JsonProperty("swap_authorized_by")
          @Schema(description = "Professor que autorizou a troca de computador (T54).")
          UUID swapAuthorizedBy,
      @JsonProperty("initial_state") InitialState initialState) {}

  @Schema(description = "Computador do laboratório.")
  public record ComputerRef(
      @Schema(example = ExampleValues.COMPUTER_ID, requiredMode = REQUIRED) UUID id,
      @Schema(example = ExampleValues.HOSTNAME, requiredMode = REQUIRED) String hostname) {}
}
