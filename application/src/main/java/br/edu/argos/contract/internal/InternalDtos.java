package br.edu.argos.contract.internal;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import br.edu.argos.contract.common.CommonDtos.UserRef;
import br.edu.argos.contract.common.ContractEnums.ClosureType;
import br.edu.argos.contract.common.ContractEnums.EventClassification;
import br.edu.argos.contract.common.ContractEnums.EventOrigin;
import br.edu.argos.contract.common.ContractEnums.EvidenceStatus;
import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.common.ExampleValues;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dados que a API entrega ao Serviço de Relatórios (T51), sem o serviço acessar o banco. Os dados
 * exigidos estão na issue #16; a estrutura é Proposta.
 */
public final class InternalDtos {

  private InternalDtos() {}

  @Schema(description = "Dados do relatório geral da sessão.")
  public record SessionReportData(
      @Schema(requiredMode = REQUIRED) ReportSession session,
      @Schema(
              description = "Participantes com entrada, saída e computadores.",
              requiredMode = REQUIRED)
          List<ReportParticipant> participants,
      @Schema(description = "Alertas da sessão, com a chave do print.", requiredMode = REQUIRED)
          List<ReportAlert> alerts) {

    public SessionReportData {
      alerts = alerts == null ? null : Collections.unmodifiableList(new ArrayList<>(alerts));
      participants =
          participants == null ? null : Collections.unmodifiableList(new ArrayList<>(participants));
    }
  }

  @Schema(description = "Dados do relatório individual do participante.")
  public record ParticipantReportData(
      @Schema(requiredMode = REQUIRED) ReportSession session,
      @Schema(requiredMode = REQUIRED) ReportParticipant participant,
      @Schema(description = "Alertas do participante.", requiredMode = REQUIRED)
          List<ReportAlert> alerts,
      @Schema(description = "Todos os eventos do participante, em ordem.", requiredMode = REQUIRED)
          List<TimelineEntry> timeline) {

    public ParticipantReportData {
      alerts = alerts == null ? null : Collections.unmodifiableList(new ArrayList<>(alerts));
      timeline = timeline == null ? null : Collections.unmodifiableList(new ArrayList<>(timeline));
    }
  }

  @Schema(description = "Sessão: título, turma, professor e horários.")
  public record ReportSession(
      @Schema(example = ExampleValues.SESSION_ID, requiredMode = REQUIRED) UUID id,
      @Schema(example = ExampleValues.SESSION_TITLE, requiredMode = REQUIRED) String title,
      @JsonProperty("class_group")
          @Schema(example = ExampleValues.CLASS_GROUP, requiredMode = REQUIRED)
          String classGroup,
      @Schema(example = "Avaliação prática de laços e funções.") String description,
      @Schema(requiredMode = REQUIRED) UserRef teacher,
      @JsonProperty("created_at")
          @Schema(example = ExampleValues.CREATED_AT, requiredMode = REQUIRED)
          Instant createdAt,
      @JsonProperty("started_at") @Schema(example = ExampleValues.STARTED_AT) Instant startedAt,
      @JsonProperty("ended_at") @Schema(example = ExampleValues.ENDED_AT) Instant endedAt,
      @Schema(example = ExampleValues.DEADLINE, requiredMode = REQUIRED) Instant deadline,
      @JsonProperty("closure_type") @Schema(example = "deadline") ClosureType closureType) {}

  @Schema(description = "Participante da sessão.")
  public record ReportParticipant(
      @JsonProperty("participant_id")
          @Schema(example = ExampleValues.PARTICIPANT_ID, requiredMode = REQUIRED)
          UUID participantId,
      @JsonProperty("participation_id")
          @Schema(example = ExampleValues.PARTICIPATION_ID, requiredMode = REQUIRED)
          UUID participationId,
      @Schema(example = ExampleValues.REGISTRATION, requiredMode = REQUIRED) String registration,
      @Schema(example = ExampleValues.PARTICIPANT_NAME, requiredMode = REQUIRED) String name,
      @Schema(example = "ended", requiredMode = REQUIRED) ParticipationStatus status,
      @JsonProperty("late_entry") @Schema(example = "false", requiredMode = REQUIRED)
          boolean lateEntry,
      @JsonProperty("joined_at")
          @Schema(description = "Entrada: primeira conexão.", example = ExampleValues.REQUESTED_AT)
          Instant joinedAt,
      @JsonProperty("left_at")
          @Schema(description = "Saída: fim da participação.", example = ExampleValues.ENDED_AT)
          Instant leftAt,
      @Schema(description = "Computadores usados.", requiredMode = REQUIRED)
          List<ReportComputer> computers) {

    public ReportParticipant {
      computers =
          computers == null ? null : Collections.unmodifiableList(new ArrayList<>(computers));
    }
  }

  @Schema(description = "Computador usado pelo participante.")
  public record ReportComputer(
      @JsonProperty("computer_id")
          @Schema(example = ExampleValues.COMPUTER_ID, requiredMode = REQUIRED)
          UUID computerId,
      @Schema(example = ExampleValues.HOSTNAME, requiredMode = REQUIRED) String hostname,
      @JsonProperty("connection_id")
          @Schema(example = ExampleValues.CONNECTION_ID, requiredMode = REQUIRED)
          UUID connectionId,
      @JsonProperty("joined_at")
          @Schema(example = ExampleValues.REQUESTED_AT, requiredMode = REQUIRED)
          Instant joinedAt,
      @JsonProperty("ended_at") @Schema(example = ExampleValues.ENDED_AT) Instant endedAt) {}

  @Schema(description = "Alerta da sessão.")
  public record ReportAlert(
      @JsonProperty("event_id") @Schema(example = ExampleValues.EVENT_ID, requiredMode = REQUIRED)
          UUID eventId,
      @JsonProperty("participant_id")
          @Schema(example = ExampleValues.PARTICIPANT_ID, requiredMode = REQUIRED)
          UUID participantId,
      @JsonProperty("participation_id")
          @Schema(example = ExampleValues.PARTICIPATION_ID, requiredMode = REQUIRED)
          UUID participationId,
      @JsonProperty("connection_id")
          @Schema(example = ExampleValues.CONNECTION_ID, requiredMode = REQUIRED)
          UUID connectionId,
      @Schema(example = "client", requiredMode = REQUIRED) EventOrigin origin,
      @Schema(example = "process_started", requiredMode = REQUIRED) String type,
      @JsonProperty("blacklist_item") @Schema(example = "Programa de IA Exemplo")
          String blacklistItem,
      @JsonProperty("occurred_at")
          @Schema(example = ExampleValues.OCCURRED_AT, requiredMode = REQUIRED)
          Instant occurredAt,
      @JsonProperty("reviewed_at") @Schema(example = ExampleValues.REVIEWED_AT) Instant reviewedAt,
      @JsonProperty("reviewed_by") @Schema(example = ExampleValues.TEACHER_ID) UUID reviewedBy,
      @Schema(description = "Print do alerta, quando houver.") ReportEvidence evidence) {}

  @Schema(description = "Print do alerta. A `storage_key` só aparece nas rotas internas.")
  public record ReportEvidence(
      @JsonProperty("evidence_id")
          @Schema(example = ExampleValues.EVIDENCE_ID, requiredMode = REQUIRED)
          UUID evidenceId,
      @JsonProperty("storage_key")
          @Schema(
              description =
                  "Chave no MinIO: sessoes/{session_id}/{participation_id}/{evidence_id}.jpg.",
              example = ExampleValues.EVIDENCE_STORAGE_KEY,
              requiredMode = REQUIRED)
          String storageKey,
      @Schema(example = ExampleValues.EVIDENCE_SHA256, requiredMode = REQUIRED) String sha256,
      @Schema(example = "received", requiredMode = REQUIRED) EvidenceStatus status) {}

  @Schema(description = "Evento da linha do tempo do participante.")
  public record TimelineEntry(
      @JsonProperty("event_id") @Schema(example = ExampleValues.EVENT_ID, requiredMode = REQUIRED)
          UUID eventId,
      @Schema(example = "client", requiredMode = REQUIRED) EventOrigin origin,
      @Schema(example = "process_started", requiredMode = REQUIRED) String type,
      @Schema(example = "alert", requiredMode = REQUIRED) EventClassification classification,
      @JsonProperty("blacklist_item") @Schema(example = "Programa de IA Exemplo")
          String blacklistItem,
      @JsonProperty("occurred_at")
          @Schema(example = ExampleValues.OCCURRED_AT, requiredMode = REQUIRED)
          Instant occurredAt,
      @JsonProperty("received_at")
          @Schema(example = ExampleValues.RECEIVED_AT, requiredMode = REQUIRED)
          Instant receivedAt,
      @Schema(
              description = "Dados observados.",
              example = "{\"name\":\"iaexemplo.exe\"}",
              requiredMode = REQUIRED,
              additionalProperties = Schema.AdditionalPropertiesValue.TRUE)
          Map<String, Object> data,
      ReportEvidence evidence) {

    public TimelineEntry {
      data = data == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }
  }
}
