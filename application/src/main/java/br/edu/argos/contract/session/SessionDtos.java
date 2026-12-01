package br.edu.argos.contract.session;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.CommonDtos.UserRef;
import br.edu.argos.contract.common.ContractEnums.ClosureType;
import br.edu.argos.contract.common.ContractEnums.SessionStatus;
import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/** DTOs da sessão de avaliação (T13). */
public final class SessionDtos {

  private SessionDtos() {}

  @Schema(
      description =
          "Sessão de avaliação. O código em texto não aparece aqui (é guardado como hash).")
  public record Session(
      @Schema(
              description = "Id da sessão.",
              example = ExampleValues.SESSION_ID,
              requiredMode = REQUIRED)
          UUID id,
      @Schema(
              description = "Título.",
              example = ExampleValues.SESSION_TITLE,
              requiredMode = REQUIRED)
          String title,
      @JsonProperty("class_group")
          @Schema(
              description = "Turma.",
              example = ExampleValues.CLASS_GROUP,
              requiredMode = REQUIRED)
          String classGroup,
      @Schema(description = "Descrição.", example = "Avaliação prática de laços e funções.")
          String description,
      @Schema(
              description = "Horário-limite.",
              example = ExampleValues.DEADLINE,
              requiredMode = REQUIRED)
          Instant deadline,
      @JsonProperty("preset_id")
          @Schema(
              description = "Preset escolhido.",
              example = ExampleValues.PRESET_ID,
              requiredMode = REQUIRED)
          UUID presetId,
      @Schema(description = "Estado.", example = "in_progress", requiredMode = REQUIRED)
          SessionStatus status,
      @JsonProperty("closure_type")
          @Schema(description = "Quem encerrou; só em sessões finalizadas.", example = "teacher")
          ClosureType closureType,
      @JsonProperty("blacklist_version")
          @Schema(
              description = "Versão vigente da blacklist da sessão.",
              example = "1",
              requiredMode = REQUIRED)
          int blacklistVersion,
      @Schema(description = "Professor responsável.", requiredMode = REQUIRED) UserRef teacher,
      @JsonProperty("created_at")
          @Schema(example = ExampleValues.CREATED_AT, requiredMode = REQUIRED)
          Instant createdAt,
      @JsonProperty("code_generated_at")
          @Schema(
              description = "Quando o código vigente foi gerado.",
              example = ExampleValues.CODE_GENERATED_AT,
              requiredMode = REQUIRED)
          Instant codeGeneratedAt,
      @JsonProperty("started_at") @Schema(example = ExampleValues.STARTED_AT) Instant startedAt,
      @JsonProperty("ended_at") @Schema(example = ExampleValues.ENDED_AT) Instant endedAt) {}

  @Schema(
      description =
          "Sessão criada, com o código em texto. Esta é a única resposta, além da troca de"
              + " código, que traz o código (Q-12).")
  public record SessionCreated(
      @Schema(example = ExampleValues.SESSION_ID, requiredMode = REQUIRED) UUID id,
      @Schema(example = ExampleValues.SESSION_TITLE, requiredMode = REQUIRED) String title,
      @JsonProperty("class_group")
          @Schema(example = ExampleValues.CLASS_GROUP, requiredMode = REQUIRED)
          String classGroup,
      @Schema(example = "Avaliação prática de laços e funções.") String description,
      @Schema(example = ExampleValues.DEADLINE, requiredMode = REQUIRED) Instant deadline,
      @JsonProperty("preset_id") @Schema(example = ExampleValues.PRESET_ID, requiredMode = REQUIRED)
          UUID presetId,
      @Schema(example = "created", requiredMode = REQUIRED) SessionStatus status,
      @JsonProperty("blacklist_version")
          @Schema(
              description = "Versão 1 gravada na criação (T13).",
              example = "1",
              requiredMode = REQUIRED)
          int blacklistVersion,
      @Schema(requiredMode = REQUIRED) UserRef teacher,
      @JsonProperty("created_at")
          @Schema(example = ExampleValues.CREATED_AT, requiredMode = REQUIRED)
          Instant createdAt,
      @JsonProperty("code_generated_at")
          @Schema(example = ExampleValues.CREATED_AT, requiredMode = REQUIRED)
          Instant codeGeneratedAt,
      @Schema(
              description = "Código de ingresso em texto. Formato definido na T13.",
              example = ExampleValues.ACCESS_CODE,
              requiredMode = REQUIRED)
          String code) {}

  @Schema(description = "Dados para criar uma sessão (RF-11).")
  public record SessionCreateRequest(
      @Schema(
              description = "Título (NOT NULL no DER rev. 3).",
              example = ExampleValues.SESSION_TITLE)
          @NotBlank
          @Size(max = 200)
          String title,
      @JsonProperty("class_group")
          @Schema(
              description = "Turma (NOT NULL no DER rev. 3).",
              example = ExampleValues.CLASS_GROUP)
          @NotBlank
          @Size(max = 100)
          String classGroup,
      @Schema(description = "Descrição.", example = "Avaliação prática de laços e funções.")
          String description,
      @Schema(
              description = "Horário-limite, obrigatório (T13, CT-013).",
              example = ExampleValues.DEADLINE)
          @NotNull
          @Future
          Instant deadline,
      @JsonProperty("preset_id")
          @Schema(
              description = "Preset, obrigatório (T13, CT-013).",
              example = ExampleValues.PRESET_ID)
          @NotNull
          UUID presetId) {}

  @Schema(description = "Troca do preset antes do início (Proposta).")
  public record SessionUpdateRequest(
      @JsonProperty("preset_id")
          @Schema(description = "Novo preset.", example = ExampleValues.PRESET_COPY_ID)
          @NotNull
          UUID presetId) {}

  @Schema(description = "Novo horário-limite (RF-14).")
  public record DeadlineUpdateRequest(
      @Schema(description = "Novo horário-limite, no futuro.", example = "2026-12-03T15:30:00Z")
          @NotNull
          @Future
          Instant deadline) {}

  @Schema(description = "Novo código de ingresso; o anterior deixa de valer (RF-12).")
  public record AccessCode(
      @Schema(
              description = "Código em texto.",
              example = ExampleValues.ACCESS_CODE,
              requiredMode = REQUIRED)
          String code,
      @JsonProperty("generated_at")
          @Schema(example = ExampleValues.CODE_GENERATED_AT, requiredMode = REQUIRED)
          Instant generatedAt) {}
}
