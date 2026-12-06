package br.edu.argos.reports.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.evidence.api.ReportEvidenceReader;
import br.edu.argos.monitoring.api.ReportEventReader;
import br.edu.argos.participation.api.ReportParticipationReader;
import br.edu.argos.reports.api.ReportDataQueries;
import br.edu.argos.sessions.api.ReportSessionReader;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
class ReportDataService implements ReportDataQueries {
  private static final Comparator<ReportEventReader.Details> EVENT_ORDER =
      Comparator.comparing(ReportEventReader.Details::occurredAt)
          .thenComparing(event -> event.connectionId().toString())
          .thenComparing(ReportEventReader.Details::sequence, Comparator.nullsLast(Long::compareTo))
          .thenComparing(ReportEventReader.Details::receivedAt)
          .thenComparing(event -> event.id().toString());

  private final ReportSessionReader sessions;
  private final ReportParticipationReader participations;
  private final ReportEventReader events;
  private final ReportEvidenceReader evidence;
  private final UserDirectory users;

  ReportDataService(
      ReportSessionReader sessions,
      ReportParticipationReader participations,
      ReportEventReader events,
      ReportEvidenceReader evidence,
      UserDirectory users) {
    this.sessions = sessions;
    this.participations = participations;
    this.events = events;
    this.evidence = evidence;
    this.users = users;
  }

  @Override
  public Optional<Data> session(UUID sessionId) {
    return sessions
        .findReportSession(sessionId)
        .map(
            session -> assemble(session, participations.findReportParticipations(sessionId), true));
  }

  @Override
  public Optional<Data> individual(UUID sessionId, UUID participationId) {
    return sessions
        .findReportSession(sessionId)
        .flatMap(
            session ->
                participations
                    .findReportParticipation(sessionId, participationId)
                    .map(participation -> assemble(session, List.of(participation), false)));
  }

  private Data assemble(
      ReportSessionReader.Details session,
      List<ReportParticipationReader.Details> participationList,
      boolean alertsOnly) {
    var userIds = new HashSet<UUID>();
    userIds.add(session.teacherId());
    participationList.forEach(participation -> userIds.add(participation.participantId()));
    var profiles = users.findProfilesByIds(userIds);
    var participants =
        participationList.stream()
            .map(
                participation ->
                    new Participant(participation, profiles.get(participation.participantId())))
            .toList();
    var byConnection = new HashMap<UUID, ReportParticipationReader.Details>();
    for (var participation : participationList) {
      for (var connection : participation.connections()) {
        byConnection.put(connection.id(), participation);
      }
    }
    var activity =
        byConnection.isEmpty()
            ? List.<ReportEventReader.Details>of()
            : events.findReportEvents(byConnection.keySet(), alertsOnly);
    var evidenceByEvent =
        activity.isEmpty()
            ? java.util.Map.<UUID, ReportEvidenceReader.Details>of()
            : evidence.findReportEvidence(
                activity.stream().map(ReportEventReader.Details::id).toList());
    var reportEvents =
        activity.stream()
            .sorted(EVENT_ORDER)
            .map(
                event -> {
                  var participation = byConnection.get(event.connectionId());
                  return new Event(
                      event,
                      participation.participantId(),
                      participation.id(),
                      evidenceByEvent.get(event.id()));
                })
            .toList();
    return new Data(session, profiles.get(session.teacherId()), participants, reportEvents);
  }
}
