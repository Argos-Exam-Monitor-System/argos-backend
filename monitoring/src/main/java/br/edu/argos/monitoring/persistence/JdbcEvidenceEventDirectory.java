package br.edu.argos.monitoring.persistence;

import br.edu.argos.monitoring.api.EvidenceEventDirectory;
import br.edu.argos.monitoring.api.PrintRegistrado;
import br.edu.argos.participation.api.EventSourceDirectory;
import br.edu.argos.participation.api.ReportParticipationReader;
import br.edu.argos.sessions.api.SessionDirectory;
import br.edu.argos.sessions.api.SessionMonitoring;
import br.edu.argos.sessions.api.SessionView;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcEvidenceEventDirectory implements EvidenceEventDirectory {

  private final JdbcClient jdbc;
  private final EventSourceDirectory sources;
  private final ReportParticipationReader participations;
  private final SessionDirectory sessions;
  private final SessionMonitoring sessionMonitoring;

  JdbcEvidenceEventDirectory(
      JdbcClient jdbc,
      EventSourceDirectory sources,
      ReportParticipationReader participations,
      SessionDirectory sessions,
      SessionMonitoring sessionMonitoring) {
    this.jdbc = jdbc;
    this.sources = sources;
    this.participations = participations;
    this.sessions = sessions;
    this.sessionMonitoring = sessionMonitoring;
  }

  @Override
  public List<PrintRegistrado> findPrints(UUID evidenceId) {
    return jdbc
        .sql(
            """
            SELECT id, conexao_id, evidencia_sha256, ocorrido_em
              FROM eventos
             WHERE evidencia_id = :id
             LIMIT 2
            """)
        .param("id", evidenceId)
        .query(
            (row, index) ->
                new StoredPrint(
                    row.getObject("id", UUID.class),
                    row.getObject("conexao_id", UUID.class),
                    row.getString("evidencia_sha256"),
                    row.getObject("ocorrido_em", OffsetDateTime.class).toInstant()))
        .list()
        .stream()
        .map(
            print -> {
              var scope = findConnection(print.connectionId()).orElseThrow();
              return new PrintRegistrado(
                  print.id(),
                  scope.sessionId(),
                  scope.participationId(),
                  print.connectionId(),
                  evidenceId,
                  print.sha256(),
                  print.occurredAt());
            })
        .toList();
  }

  @Override
  public Optional<Scope> findConnection(UUID connectionId) {
    return sources
        .find(connectionId)
        .map(source -> new Scope(source.sessionId(), source.participationId(), connectionId));
  }

  @Override
  public boolean hasParticipation(UUID sessionId, UUID participationId) {
    return participations.findReportParticipation(sessionId, participationId).isPresent();
  }

  @Override
  public Optional<UUID> findTeacher(UUID eventId) {
    return jdbc.sql("SELECT conexao_id FROM eventos WHERE id = :id")
        .param("id", eventId)
        .query(UUID.class)
        .optional()
        .flatMap(this::findConnection)
        .flatMap(scope -> sessions.findSession(scope.sessionId()))
        .map(SessionView::teacherId);
  }

  @Override
  public Optional<Instant> lockSessionEnd(UUID sessionId) {
    return sessionMonitoring.lockSessionEnd(sessionId);
  }

  private record StoredPrint(UUID id, UUID connectionId, String sha256, Instant occurredAt) {}
}
