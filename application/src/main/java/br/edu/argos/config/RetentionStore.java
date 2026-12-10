package br.edu.argos.config;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@ConditionalOnProperty(
    name = "argos.retention.enabled",
    havingValue = "true",
    matchIfMissing = true)
class RetentionStore {

  private final JdbcClient jdbc;

  RetentionStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** As linhas dependentes e os pais são removidos na mesma transação. */
  @Transactional
  Batch deleteBatch(Instant cutoff, int size) {
    jdbc.sql("SELECT set_config('lock_timeout', '1s', true)").query(String.class).single();
    jdbc.sql("SELECT set_config('statement_timeout', '5s', true)").query(String.class).single();
    if (!jdbc.sql("SELECT pg_try_advisory_xact_lock(hashtextextended('argos:t29:retention', 0))")
        .query(Boolean.class)
        .single()) {
      return new Batch(false, 0, 0, 0, 0, 0);
    }
    var time = cutoff.atOffset(ZoneOffset.UTC);
    var reports = reports(time, size);
    int reservations = deleteReports(reports);
    var events = events(time, size - reports.size());
    int evidenceCount = 0;
    int eventCount = 0;
    int deferred = 0;
    for (var row : events) {
      if (row.evidenceId() != null && !lockEvidence(row.evidenceId())) {
        deferred++;
        continue;
      }
      // A consulta é posterior à trava da sessão e enxerga pedidos já confirmados.
      if (reportUses(row)) {
        deferred++;
        continue;
      }
      if (row.evidenceId() != null) {
        int deleted =
            jdbc.sql(
                    """
                DELETE FROM evidencias
                 WHERE id = :id AND status_evidencia <> 'pendente'
                   AND GREATEST(criado_em, COALESCE(recebida_em, criado_em)) < :cutoff
                   AND NOT EXISTS (
                       SELECT 1 FROM avisos_evidencias a WHERE a.evidencia_id = :id
                         AND a.reconciliado_em IS NULL AND a.rejeicao IS NULL
                   )
                """)
                .param("id", row.evidenceId())
                .param("cutoff", time)
                .update();
        if (deleted == 0) {
          deferred++;
          continue;
        }
        evidenceCount += deleted;
      }
      eventCount +=
          jdbc.sql("DELETE FROM eventos WHERE id = :id").param("id", row.eventId()).update();
    }
    return new Batch(true, eventCount, evidenceCount, reports.size(), reservations, deferred);
  }

  private List<UUID> reports(OffsetDateTime cutoff, int size) {
    return jdbc.sql(
            """
            SELECT r.id
              FROM relatorios r
             WHERE r.status_geracao = 'pronto'
               AND r.gerado_em IS NOT NULL
               AND GREATEST(r.solicitado_em, r.gerado_em) < :cutoff
               AND NOT EXISTS (
                   SELECT 1 FROM reservas_geracao_relatorio g WHERE g.report_id = r.id
                     AND g.recibo IS NULL
                     AND (g.expira_em > clock_timestamp() OR g.finalizacao_id IS NOT NULL)
               )
               AND NOT EXISTS (
                   SELECT 1 FROM event_publication p WHERE p.completion_date IS NULL
                     AND strpos(p.serialized_event, r.id::text) > 0
               )
             ORDER BY r.gerado_em, r.id LIMIT :size FOR UPDATE OF r
            """)
        .param("cutoff", cutoff)
        .param("size", size)
        .query(UUID.class)
        .list();
  }

  private int deleteReports(List<UUID> ids) {
    if (ids.isEmpty()) {
      return 0;
    }
    int reservations =
        jdbc.sql("DELETE FROM reservas_geracao_relatorio WHERE report_id IN (:ids)")
            .param("ids", ids)
            .update();
    jdbc.sql("DELETE FROM relatorios WHERE id IN (:ids)").param("ids", ids).update();
    return reservations;
  }

  private List<EventCandidate> events(OffsetDateTime cutoff, int size) {
    return jdbc.sql(
            """
            SELECT e.id, ev.id AS evidence_id, p.id AS participation_id, s.id AS session_id
              FROM eventos e
              JOIN conexoes c ON c.id = e.conexao_id
              JOIN participacoes p ON p.id = c.participacao_id
              JOIN sessoes_avaliacao s ON s.id = p.sessao_id
              LEFT JOIN evidencias ev ON ev.evento_id = e.id
             WHERE e.recebido_em < :cutoff AND e.origem = 'servidor'
               AND e.tipo_evento NOT IN ('hmac_key_reissued', 'event_chain_broken',
                                         'client_restarted_offline')
               AND (ev.id IS NULL OR (ev.status_evidencia <> 'pendente'
                   AND GREATEST(ev.criado_em, COALESCE(ev.recebida_em, ev.criado_em)) < :cutoff))
               AND NOT EXISTS (
                   SELECT 1 FROM relatorios r
                    WHERE r.sessao_id = s.id AND (r.participacao_id IS NULL OR r.participacao_id = p.id)
                      AND r.status_geracao IN ('pendente','processando')
               )
               AND NOT EXISTS (
                   SELECT 1 FROM avisos_evidencias a
                    WHERE a.evidencia_id = ev.id AND a.reconciliado_em IS NULL AND a.rejeicao IS NULL
               )
               AND NOT EXISTS (
                   SELECT 1 FROM eventos a WHERE a.tipo_evento IN ('evidence_inconsistent','evidence_event_missing')
                      AND a.id <> e.id AND (a.dados_evento->>'event_id' = e.id::text
                                           OR a.dados_evento->>'evidence_id' = ev.id::text)
               )
               AND NOT EXISTS (
                   SELECT 1 FROM event_publication publication WHERE completion_date IS NULL
                     AND (strpos(serialized_event, e.id::text) > 0
                          OR strpos(serialized_event, ev.id::text) > 0)
               )
             ORDER BY e.recebido_em, e.id LIMIT :size FOR UPDATE OF e, s
            """)
        .param("cutoff", cutoff)
        .param("size", size)
        .query(
            (row, index) ->
                new EventCandidate(
                    row.getObject("id", UUID.class), row.getObject("evidence_id", UUID.class),
                    row.getObject("participation_id", UUID.class),
                        row.getObject("session_id", UUID.class)))
        .list();
  }

  private boolean lockEvidence(UUID id) {
    return jdbc.sql("SELECT pg_try_advisory_xact_lock(hashtextextended('evidence:' || :id, 0))")
        .param("id", id.toString())
        .query(Boolean.class)
        .single();
  }

  private boolean reportUses(EventCandidate row) {
    return jdbc.sql(
            """
            SELECT EXISTS (
                SELECT 1 FROM relatorios WHERE sessao_id = :session
                  AND (participacao_id IS NULL OR participacao_id = :participation)
                  AND status_geracao IN ('pendente', 'processando')
            )
            """)
        .param("session", row.sessionId())
        .param("participation", row.participationId())
        .query(Boolean.class)
        .single();
  }

  @Transactional(readOnly = true, timeout = 5)
  List<Protection> sampleProtections(Instant cutoff, int size) {
    return jdbc.sql(
            """
            WITH samples AS (
              (SELECT 't20' AS reason, recebido_em AS age FROM eventos
                WHERE recebido_em < :cutoff AND
                    (origem = 'cliente' OR tipo_evento IN ('hmac_key_reissued', 'event_chain_broken',
                                                         'client_restarted_offline'))
                ORDER BY recebido_em LIMIT :size)
              UNION ALL
              (SELECT 'evidencia_pendente' AS reason, criado_em AS age FROM evidencias
                WHERE status_evidencia = 'pendente' AND criado_em < :cutoff
                ORDER BY criado_em LIMIT :size)
              UNION ALL
              (SELECT 'relatorio_' || status_geracao::text, solicitado_em AS age FROM relatorios
                WHERE solicitado_em < :cutoff AND status_geracao IN ('falhou', 'pendente', 'processando')
                ORDER BY solicitado_em LIMIT :size)
              UNION ALL
              (SELECT 'aviso_legado_sem_origem', primeiro_aviso_em AS age FROM avisos_evidencias
                WHERE primeiro_aviso_em < :cutoff AND origem_pendente AND conexao_id IS NULL
                ORDER BY primeiro_aviso_em LIMIT :size)
            )
            SELECT reason, count(*) AS count, min(age) AS oldest FROM samples GROUP BY reason ORDER BY reason
            """)
        .param("cutoff", cutoff.atOffset(ZoneOffset.UTC))
        .param("size", size)
        .query(
            (row, index) ->
                new Protection(
                    row.getString("reason"),
                    row.getInt("count"),
                    row.getObject("oldest", OffsetDateTime.class).toInstant()))
        .list();
  }

  record Batch(boolean ran, int events, int evidence, int reports, int reservations, int deferred) {

    int rootCount() {
      return events + reports;
    }
  }

  private record EventCandidate(
      UUID eventId, UUID evidenceId, UUID participationId, UUID sessionId) {}

  record Protection(String reason, int count, Instant oldest) {}
}
