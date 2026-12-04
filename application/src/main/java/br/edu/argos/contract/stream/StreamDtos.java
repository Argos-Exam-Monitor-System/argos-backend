package br.edu.argos.contract.stream;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.CommonDtos.ParticipantRef;
import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ContractEnums.ReportStatus;
import br.edu.argos.contract.common.ContractEnums.ReportType;
import br.edu.argos.contract.common.ContractEnums.SessionStatus;
import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Conteúdo das mensagens SSE da sessão (T21). Estrutura: Proposta. */
public final class StreamDtos {

  private StreamDtos() {}

  @Schema(description = "`data` da mensagem `event: participante`.")
  public record ParticipantMessage(
      @Schema(example = "approved", requiredMode = REQUIRED) ParticipantChange kind,
      @JsonProperty("participation_id")
          @Schema(example = ExampleValues.PARTICIPATION_ID, requiredMode = REQUIRED)
          UUID participationId,
      @JsonProperty("connection_id") @Schema(example = ExampleValues.CONNECTION_ID)
          UUID connectionId,
      @Schema(requiredMode = REQUIRED) ParticipantRef participant,
      @Schema(example = "approved", requiredMode = REQUIRED) ParticipationStatus status,
      @JsonProperty("occurred_at")
          @Schema(example = ExampleValues.APPROVED_AT, requiredMode = REQUIRED)
          Instant occurredAt) {}

  /** Mudança anunciada na mensagem de participante (Issue #18). */
  @Schema(
      enumAsRef = true,
      description =
          "Pedido, aprovado, conectado, desconectado ou saída voluntária confirmada"
              + " (PD-05 do Plano v5.6).")
  public enum ParticipantChange {
    requested,
    approved,
    connected,
    disconnected,
    left
  }

  @Schema(
      description =
          "`data` da mensagem `event: sessao`. A troca de código não leva o código em texto.")
  public record SessionMessage(
      @Schema(example = "deadline_changed", requiredMode = REQUIRED) SessionChange kind,
      @JsonProperty("session_id")
          @Schema(example = ExampleValues.SESSION_ID, requiredMode = REQUIRED)
          UUID sessionId,
      @Schema(example = "in_progress", requiredMode = REQUIRED) SessionStatus status,
      @Schema(example = "2026-12-03T15:30:00Z", requiredMode = REQUIRED) Instant deadline,
      @JsonProperty("occurred_at")
          @Schema(example = ExampleValues.SERVER_TIME, requiredMode = REQUIRED)
          Instant occurredAt) {}

  /** Mudança anunciada na mensagem de sessão (Issue #18). */
  @Schema(enumAsRef = true, description = "Horário-limite, código ou encerramento.")
  public enum SessionChange {
    deadline_changed,
    code_changed,
    ended
  }

  @Schema(description = "`data` da mensagem `event: relatorio`.")
  public record ReportMessage(
      @JsonProperty("report_id") @Schema(example = ExampleValues.REPORT_ID, requiredMode = REQUIRED)
          UUID reportId,
      @JsonProperty("session_id")
          @Schema(example = ExampleValues.SESSION_ID, requiredMode = REQUIRED)
          UUID sessionId,
      @JsonProperty("participation_id") @Schema(example = ExampleValues.PARTICIPATION_ID)
          UUID participationId,
      @Schema(example = "individual", requiredMode = REQUIRED) ReportType type,
      @Schema(example = "ready", requiredMode = REQUIRED) ReportStatus status,
      @JsonProperty("occurred_at")
          @Schema(example = ExampleValues.REPORT_GENERATED_AT, requiredMode = REQUIRED)
          Instant occurredAt) {}
}
