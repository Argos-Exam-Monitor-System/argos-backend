package br.edu.argos.reports.api;

import br.edu.argos.auth.api.UserProfile;
import br.edu.argos.evidence.api.ReportEvidenceReader;
import br.edu.argos.monitoring.api.ReportEventReader;
import br.edu.argos.participation.api.ReportParticipationReader;
import br.edu.argos.sessions.api.ReportSessionReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read-only report data composed from the owning modules. */
public interface ReportDataQueries {
  Optional<Data> session(UUID sessionId);

  Optional<Data> individual(UUID sessionId, UUID participationId);

  record Data(
      ReportSessionReader.Details session,
      UserProfile teacher,
      List<Participant> participants,
      List<Event> events) {

    public Data {
      participants =
          participants == null ? null : Collections.unmodifiableList(new ArrayList<>(participants));
      events = events == null ? null : Collections.unmodifiableList(new ArrayList<>(events));
    }
  }

  record Participant(ReportParticipationReader.Details participation, UserProfile user) {}

  record Event(
      ReportEventReader.Details details,
      UUID participantId,
      UUID participationId,
      ReportEvidenceReader.Details evidence) {}
}
