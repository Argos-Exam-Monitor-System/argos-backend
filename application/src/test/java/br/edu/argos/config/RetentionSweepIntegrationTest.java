package br.edu.argos.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.persistence.RelationalFixtures;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class RetentionSweepIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  private static final Instant WINDOW = Instant.parse("2026-12-08T06:00:00Z");
  private static final OffsetDateTime CUT =
      WINDOW.minus(Duration.ofDays(180)).atOffset(ZoneOffset.UTC);
  private static final OffsetDateTime OLD = CUT.minusSeconds(1);
  private static final OffsetDateTime RECENT = CUT.plusSeconds(1);
  private static JdbcTemplate jdbc;
  private static RelationalFixtures fixture;
  private static TransactionTemplate tx;
  private static RetentionStore store;

  @BeforeAll
  static void migrate() {
    var dataSource =
        new DriverManagerDataSource(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    Flyway.configure().dataSource(dataSource).load().migrate();
    jdbc = new JdbcTemplate(dataSource);
    fixture = new RelationalFixtures(jdbc);
    tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    store =
        new RetentionStore(JdbcClient.create(dataSource)) {
          @Override
          Batch deleteBatch(Instant cutoff, int size) {
            return tx.execute(status -> super.deleteBatch(cutoff, size));
          }
        };
  }

  @Test
  @DisplayName("T29 NFR-32 — corte estrito, proteção T20 e dependências da T23/T48")
  void expiresEligibleParentsAndChildrenButPreservesDependencies() {
    var teacher = fixture.user();
    var session = fixture.session(teacher, fixture.preset());
    var participation = fixture.participation(session, fixture.user());
    var connection = fixture.connection(participation, fixture.computer());
    var event = serverEvent(connection, OLD);
    var exactlyOld = serverEvent(connection, CUT);
    var recent = serverEvent(connection, RECENT);
    var recentEvidence = serverEvent(connection, OLD);
    var cutoffEvidence = serverEvent(connection, OLD);
    var evidenceId = evidence(event, OLD);
    var protectedEvidence = evidence(recentEvidence, RECENT);
    var exactEvidence = evidence(cutoffEvidence, CUT);
    var clientEvent = fixture.event(connection, 1);
    jdbc.update("UPDATE eventos SET recebido_em=? WHERE id=?", OLD, clientEvent);
    var linkedEvidence = evidence(clientEvent, OLD);
    var hmacAnchor = serverEvent(connection, OLD);
    jdbc.update("UPDATE eventos SET tipo_evento='hmac_key_reissued' WHERE id=?", hmacAnchor);
    var chainAlert = serverEvent(connection, OLD);
    jdbc.update("UPDATE eventos SET tipo_evento='event_chain_broken' WHERE id=?", chainAlert);
    var legacy = UUID.randomUUID();
    jdbc.update(
        """
        INSERT INTO avisos_evidencias
          (evidencia_id, storage_key, sha256, tamanho_bytes, recebida_em, primeiro_aviso_em, origem_pendente)
        VALUES (?, 'fixture', ?, 100, ?, ?, true)
        """,
        legacy,
        "a".repeat(64),
        OLD,
        OLD);
    var audit = UUID.randomUUID();
    jdbc.update(
        """
        INSERT INTO auditoria (id, usuario_id, sessao_id, acao, entidade, entidade_id, ocorrido_em)
        VALUES (?, ?, ?, 'fixture', 'evento', ?, ?)
        """,
        audit,
        teacher,
        session,
        event,
        OLD);
    var report = readyReport(session, teacher, OLD);
    var atCutoff = readyReport(session, teacher, CUT);
    var reserved = readyReport(session, teacher, OLD);
    var activeSession = fixture.session(teacher, fixture.preset());
    var activeConnection =
        fixture.connection(
            fixture.participation(activeSession, fixture.user()), fixture.computer());
    var usedByActiveReport = serverEvent(activeConnection, OLD);
    var active = fixture.report(activeSession, null, teacher, "geral");
    jdbc.update("UPDATE relatorios SET solicitado_em=? WHERE id=?", OLD, active);
    reserve(report, OLD, false);
    reserve(reserved, RECENT, true);
    var waitingPublication = readyReport(session, teacher, OLD);
    jdbc.update(
        """
        INSERT INTO event_publication
          (id, publication_date, listener_id, serialized_event, event_type, completion_attempts, status)
        VALUES (?, ?, 'reports.request-publisher', ?, 'Report', 0, 'FAILED')
        """,
        UUID.randomUUID(),
        OLD,
        "{\"reportId\":\"" + waitingPublication + "\"}");
    var failed = fixture.report(session, null, teacher, "geral");
    jdbc.update(
        "UPDATE relatorios SET solicitado_em=?, status_geracao='falhou' WHERE id=?", OLD, failed);

    var sweep =
        new RetentionSweep(
            store,
            Clock.fixed(WINDOW, ZoneOffset.UTC),
            "03:00",
            "America/Fortaleza",
            500,
            10,
            Duration.ofMinutes(1));
    sweep.checkWindow();
    sweep.checkWindow();

    assertThat(ids("SELECT id FROM eventos"))
        .contains(
            exactlyOld,
            recent,
            recentEvidence,
            cutoffEvidence,
            clientEvent,
            hmacAnchor,
            chainAlert,
            usedByActiveReport)
        .doesNotContain(event);
    assertThat(ids("SELECT id FROM evidencias"))
        .contains(protectedEvidence, exactEvidence, linkedEvidence)
        .doesNotContain(evidenceId);
    assertThat(ids("SELECT id FROM relatorios"))
        .contains(atCutoff, reserved, waitingPublication, active, failed)
        .doesNotContain(report);
    assertThat(ids("SELECT report_id FROM reservas_geracao_relatorio"))
        .contains(reserved)
        .doesNotContain(report);
    assertThat(ids("SELECT id FROM sessoes_avaliacao")).contains(session, activeSession);
    assertThat(ids("SELECT id FROM auditoria")).contains(audit);
    assertThat(ids("SELECT evidencia_id FROM avisos_evidencias")).contains(legacy);
  }

  @Test
  void restartsAfterMissingTheWindowAndKeepsItsCutoffAndBatchLimit() {
    var teacher = fixture.user();
    var session = fixture.session(teacher, fixture.preset());
    var first = readyReport(session, teacher, OLD);
    var second = readyReport(session, teacher, OLD);
    var atCutoff = readyReport(session, teacher, CUT);
    // A aplicação só volta às 07:00 no fuso configurado. O corte continua sendo o das 03:00.
    var restart = Clock.fixed(WINDOW.plus(Duration.ofHours(4)), ZoneOffset.UTC);
    var sweep =
        new RetentionSweep(
            store, restart, "03:00", "America/Fortaleza", 1, 1, Duration.ofMinutes(1));
    sweep.checkWindow();
    assertThat(
            ids("SELECT id FROM relatorios").stream()
                .filter(id -> id.equals(first) || id.equals(second)))
        .hasSize(1);
    sweep.checkWindow();
    assertThat(
            ids("SELECT id FROM relatorios").stream()
                .filter(id -> id.equals(first) || id.equals(second)))
        .hasSize(1);

    new RetentionSweep(store, restart, "03:00", "America/Fortaleza", 500, 10, Duration.ofMinutes(1))
        .checkWindow();
    assertThat(ids("SELECT id FROM relatorios")).contains(atCutoff).doesNotContain(first, second);
  }

  @Test
  void excludesAnotherWorkerAndRollsBackTheWholeBatchOnFailure() {
    var teacher = fixture.user();
    var session = fixture.session(teacher, fixture.preset());
    var report = readyReport(session, teacher, OLD);
    reserve(report, OLD, false);
    tx.executeWithoutResult(
        status -> {
          jdbc.queryForList(
              "SELECT pg_advisory_xact_lock(hashtextextended('argos:t29:retention', 0))");
          var another =
              java.util.concurrent.CompletableFuture.supplyAsync(
                  () -> store.deleteBatch(CUT.toInstant(), 500));
          assertThat(another.join().ran()).isFalse();
        });

    assertThatThrownBy(
            () ->
                tx.executeWithoutResult(
                    status -> {
                      assertThat(store.deleteBatch(CUT.toInstant(), 500).reports()).isPositive();
                      throw new IllegalStateException("fixture rollback");
                    }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(ids("SELECT id FROM relatorios")).contains(report);
    assertThat(ids("SELECT report_id FROM reservas_geracao_relatorio")).contains(report);
    assertThat(store.deleteBatch(CUT.toInstant(), 500).reports()).isPositive();
    assertThat(store.deleteBatch(CUT.toInstant(), 500).reports()).isZero();
    assertThat(ids("SELECT id FROM relatorios")).doesNotContain(report);
  }

  private UUID serverEvent(UUID connection, OffsetDateTime time) {
    var id = UUID.randomUUID();
    fixture.event(id, connection, "servidor", null, null);
    jdbc.update("UPDATE eventos SET recebido_em=? WHERE id=?", time, id);
    return id;
  }

  private UUID evidence(UUID event, OffsetDateTime time) {
    var id = fixture.evidence(event, "b".repeat(64));
    jdbc.update(
        "UPDATE evidencias SET criado_em=?, recebida_em=?, status_evidencia='recebida' WHERE id=?",
        time,
        time,
        id);
    return id;
  }

  private UUID readyReport(UUID session, UUID teacher, OffsetDateTime generated) {
    var id = fixture.report(session, null, teacher, "geral");
    jdbc.update(
        "UPDATE relatorios SET solicitado_em=?, gerado_em=?, status_geracao='pronto' WHERE id=?",
        OLD,
        generated,
        id);
    return id;
  }

  private void reserve(UUID report, OffsetDateTime until, boolean finalizing) {
    if (finalizing) {
      jdbc.update(
          """
          INSERT INTO reservas_geracao_relatorio
            (report_id, tentativa_id, token, versao, expira_em, finalizacao_id, chave_temporaria,
             versao_temporaria, chave_definitiva, sha256, tamanho, paginas)
          VALUES (?, ?, ?, 1, ?, ?, 'tmp/fixture', 'version', 'reports/fixture', ?, 100, 2)
          """,
          report,
          UUID.randomUUID(),
          UUID.randomUUID(),
          until,
          UUID.randomUUID(),
          "a".repeat(64));
    } else {
      jdbc.update(
          """
          INSERT INTO reservas_geracao_relatorio (report_id, tentativa_id, token, versao, expira_em)
          VALUES (?, ?, ?, 1, ?)
          """,
          report,
          UUID.randomUUID(),
          UUID.randomUUID(),
          until);
    }
  }

  private java.util.List<UUID> ids(String query) {
    return jdbc.queryForList(query, UUID.class);
  }
}
