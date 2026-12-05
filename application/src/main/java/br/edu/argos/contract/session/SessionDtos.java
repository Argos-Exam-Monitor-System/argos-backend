package br.edu.argos.contract.session;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.CommonDtos.UserRef;
import br.edu.argos.contract.common.ContractEnums.ClosureType;
import br.edu.argos.contract.common.ContractEnums.SessionStatus;
import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/**
 * Sessão de exemplo usada pela coordenação (T28). As rotas da sessão estão no módulo {@code
 * sessions} (T13; SPEC-011), com um DTO de mesmas anotações.
 */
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
}
