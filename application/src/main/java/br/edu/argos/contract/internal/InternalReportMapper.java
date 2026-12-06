package br.edu.argos.contract.internal;

import br.edu.argos.contract.common.CommonDtos.UserRef;
import br.edu.argos.contract.common.ContractEnums.ClosureType;
import br.edu.argos.contract.common.ContractEnums.EventClassification;
import br.edu.argos.contract.common.ContractEnums.EventOrigin;
import br.edu.argos.contract.common.ContractEnums.EvidenceStatus;
import br.edu.argos.contract.common.ContractEnums.ParticipationStatus;
import br.edu.argos.contract.internal.InternalDtos.ParticipantReportData;
import br.edu.argos.contract.internal.InternalDtos.ReportAlert;
import br.edu.argos.contract.internal.InternalDtos.ReportComputer;
import br.edu.argos.contract.internal.InternalDtos.ReportEvidence;
import br.edu.argos.contract.internal.InternalDtos.ReportParticipant;
import br.edu.argos.contract.internal.InternalDtos.ReportSession;
import br.edu.argos.contract.internal.InternalDtos.SessionReportData;
import br.edu.argos.contract.internal.InternalDtos.TimelineEntry;
import br.edu.argos.evidence.api.ReportEvidenceReader;
import br.edu.argos.monitoring.api.ReportEventReader.Classification;
import br.edu.argos.reports.api.ReportDataQueries.Data;
import br.edu.argos.reports.api.ReportDataQueries.Event;
import br.edu.argos.reports.api.ReportDataQueries.Participant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** Maps the read model to the published T51 payloads. */
final class InternalReportMapper {
  private static final TypeReference<Map<String, Object>> EVENT_DATA = new TypeReference<>() {};
  private final ObjectMapper json;

  InternalReportMapper(ObjectMapper json) {
    this.json = json;
  }

  SessionReportData session(Data report) {
    return new SessionReportData(
        sessionDetails(report),
        report.participants().stream().map(InternalReportMapper::participant).toList(),
        alerts(report));
  }

  ParticipantReportData individual(Data report) {
    return new ParticipantReportData(
        sessionDetails(report),
        participant(report.participants().getFirst()),
        alerts(report),
        report.events().stream().map(this::timelineEntry).toList());
  }

  private static ReportSession sessionDetails(Data report) {
    var session = report.session();
    return new ReportSession(
        session.id(),
        session.title(),
        session.classGroup(),
        session.description(),
        new UserRef(report.teacher().id(), report.teacher().name()),
        session.createdAt(),
        session.startedAt(),
        session.endedAt(),
        session.deadline(),
        session.closure() == null ? null : ClosureType.valueOf(wire(session.closure())));
  }

  private static ReportParticipant participant(Participant item) {
    var participant = item.participation();
    var computers =
        participant.connections().stream()
            .map(
                connection ->
                    new ReportComputer(
                        connection.computerId(),
                        connection.hostname(),
                        connection.id(),
                        connection.joinedAt(),
                        connection.endedAt()))
            .toList();
    return new ReportParticipant(
        item.user().id(),
        participant.id(),
        item.user().registration(),
        item.user().name(),
        ParticipationStatus.valueOf(wire(participant.status())),
        participant.lateEntry(),
        computers.isEmpty() ? null : computers.getFirst().joinedAt(),
        participant.endedAt(),
        computers);
  }

  private static List<ReportAlert> alerts(Data report) {
    return report.events().stream()
        .filter(event -> event.details().classification() == Classification.ALERT)
        .map(
            event -> {
              var details = event.details();
              return new ReportAlert(
                  details.id(),
                  event.participantId(),
                  event.participationId(),
                  details.connectionId(),
                  EventOrigin.valueOf(wire(details.origin())),
                  details.type(),
                  details.blacklistItem(),
                  details.occurredAt(),
                  details.reviewedAt(),
                  details.reviewedBy(),
                  evidence(event.evidence()));
            })
        .toList();
  }

  private TimelineEntry timelineEntry(Event event) {
    var details = event.details();
    return new TimelineEntry(
        details.id(),
        EventOrigin.valueOf(wire(details.origin())),
        details.type(),
        EventClassification.valueOf(wire(details.classification())),
        details.blacklistItem(),
        details.occurredAt(),
        details.receivedAt(),
        json.readValue(details.dataJson(), EVENT_DATA),
        evidence(event.evidence()));
  }

  private static ReportEvidence evidence(ReportEvidenceReader.Details evidence) {
    return evidence == null
        ? null
        : new ReportEvidence(
            evidence.id(),
            evidence.storageKey(),
            evidence.sha256(),
            EvidenceStatus.valueOf(wire(evidence.status())));
  }

  private static String wire(Enum<?> value) {
    return value.name().toLowerCase(Locale.ROOT);
  }
}
