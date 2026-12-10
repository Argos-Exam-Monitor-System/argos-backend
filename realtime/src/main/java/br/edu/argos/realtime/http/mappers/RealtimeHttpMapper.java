package br.edu.argos.realtime.http.mappers;

import br.edu.argos.realtime.http.dto.EventDtos;
import br.edu.argos.realtime.http.dto.EventDtos.EvidenceRef;
import br.edu.argos.realtime.http.dto.SharedSchemas.EventClassification;
import br.edu.argos.realtime.http.dto.SharedSchemas.EventOrigin;
import br.edu.argos.realtime.http.dto.SharedSchemas.EvidenceStatus;
import br.edu.argos.realtime.http.dto.SharedSchemas.Page;
import br.edu.argos.realtime.http.dto.SharedSchemas.ParticipantRef;
import br.edu.argos.realtime.http.dto.SharedSchemas.ParticipationStatus;
import br.edu.argos.realtime.http.dto.SharedSchemas.ReportStatus;
import br.edu.argos.realtime.http.dto.SharedSchemas.ReportType;
import br.edu.argos.realtime.http.dto.SharedSchemas.SessionStatus;
import br.edu.argos.realtime.http.dto.StreamDtos.ParticipantChange;
import br.edu.argos.realtime.http.dto.StreamDtos.ParticipantMessage;
import br.edu.argos.realtime.http.dto.StreamDtos.ReportMessage;
import br.edu.argos.realtime.http.dto.StreamDtos.SessionChange;
import br.edu.argos.realtime.http.dto.StreamDtos.SessionMessage;
import br.edu.argos.realtime.usecases.DashboardUpdate;
import br.edu.argos.realtime.usecases.EventView;
import br.edu.argos.realtime.usecases.ListSessionEventsUseCase;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Converte os resultados do {@code realtime} no contrato v1 (SPEC-006, seções 7.9 e 7.10). */
@Component
public class RealtimeHttpMapper {

  private static final TypeReference<Map<String, Object>> OBJECT = new TypeReference<>() {};

  private final JsonMapper json;

  RealtimeHttpMapper(JsonMapper json) {
    this.json = json;
  }

  public EventDtos.EventView toResponse(EventView event) {
    return new EventDtos.EventView(
        event.id(),
        event.participationId(),
        event.connectionId(),
        EventOrigin.valueOf(lower(event.origin())),
        event.sequence(),
        event.type(),
        EventClassification.valueOf(lower(event.classification())),
        event.blacklistItem(),
        event.blacklistVersion(),
        json.readValue(event.dataJson(), OBJECT),
        event.occurredAt(),
        event.receivedAt(),
        event.classificationDivergence(),
        event.evidence() == null
            ? null
            : new EvidenceRef(
                event.evidence().id(),
                EvidenceStatus.valueOf(lower(event.evidence().status())),
                event.evidence().sha256()),
        event.reviewedAt(),
        event.reviewedBy());
  }

  public Page<EventDtos.EventView> toResponse(ListSessionEventsUseCase.Result result) {
    return new Page<>(
        result.items().stream().map(this::toResponse).toList(),
        result.page(),
        result.size(),
        result.totalItems(),
        result.totalPages());
  }

  /** Filtro de classificação da consulta; {@code null} não filtra. */
  public EventView.Classification toClassification(EventClassification classification) {
    if (classification == null) {
      return null;
    }
    return classification == EventClassification.alert
        ? EventView.Classification.ALERT
        : EventView.Classification.RECORD;
  }

  /** Nome do {@code event:} e conteúdo do {@code data:} de uma atualização (seção 7.3). */
  public Message toMessage(DashboardUpdate update) {
    return switch (update) {
      case DashboardUpdate.ParticipantUpdate participant ->
          new Message(
              "participante",
              new ParticipantMessage(
                  ParticipantChange.valueOf(lower(participant.kind())),
                  participant.participationId(),
                  participant.connectionId(),
                  new ParticipantRef(
                      participant.participantId(), participant.registration(), participant.name()),
                  ParticipationStatus.valueOf(lower(participant.status())),
                  participant.occurredAt()));
      case DashboardUpdate.EventUpdate event ->
          new Message(
              event.event().countsAsAlert() ? "alerta" : "evento", toResponse(event.event()));
      case DashboardUpdate.SessionUpdate session ->
          new Message(
              "sessao",
              new SessionMessage(
                  SessionChange.valueOf(lower(session.kind())),
                  session.sessionId(),
                  SessionStatus.valueOf(lower(session.status())),
                  session.deadline(),
                  session.occurredAt()));
      case DashboardUpdate.ReportUpdate report ->
          new Message(
              "relatorio",
              new ReportMessage(
                  report.reportId(),
                  report.sessionId(),
                  report.participationId(),
                  ReportType.valueOf(lower(report.type())),
                  ReportStatus.valueOf(lower(report.status())),
                  report.occurredAt()));
    };
  }

  /** JSON compacto de {@code data:}, com as mesmas regras das respostas HTTP. */
  public String toJson(Object data) {
    return json.writeValueAsString(data);
  }

  private static String lower(Enum<?> value) {
    return value.name().toLowerCase(Locale.ROOT);
  }

  public record Message(String name, Object data) {}
}
