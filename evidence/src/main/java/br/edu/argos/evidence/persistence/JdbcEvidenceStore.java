package br.edu.argos.evidence.persistence;

import br.edu.argos.evidence.domain.EvidenceReceipt;
import br.edu.argos.evidence.persistence.entities.Evidencia;
import br.edu.argos.evidence.ports.EvidenceStore;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcEvidenceStore implements EvidenceStore {

  private final JdbcClient jdbc;
  private final EntityManager entities;

  JdbcEvidenceStore(JdbcClient jdbc, EntityManager entities) {
    this.jdbc = jdbc;
    this.entities = entities;
  }

  @Override
  public void lock(UUID evidenceId) {
    jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended('evidence:' || :id, 0))")
        .param("id", evidenceId.toString())
        .query((row, index) -> true)
        .single();
  }

  @Override
  public Instant now() {
    return jdbc.sql("SELECT clock_timestamp()").query(OffsetDateTime.class).single().toInstant();
  }

  @Override
  public Optional<Evidencia> find(UUID evidenceId) {
    return Optional.ofNullable(entities.find(Evidencia.class, evidenceId));
  }

  @Override
  public boolean hasEvidenceForEvent(UUID eventId) {
    return jdbc.sql("SELECT EXISTS(SELECT 1 FROM evidencias WHERE evento_id = :eventId)")
        .param("eventId", eventId)
        .query(Boolean.class)
        .single();
  }

  @Override
  public void insert(Evidencia evidence) {
    entities.persist(evidence);
  }

  @Override
  public Optional<StoredReceipt> findReceipt(UUID evidenceId) {
    return jdbc.sql(
            """
            SELECT storage_key, sha256, tamanho_bytes, recebida_em, conexao_id,
                   primeiro_aviso_em, reconciliado_em IS NOT NULL OR rejeicao IS NOT NULL AS resolved,
                   alerta_sem_evento_id
              FROM avisos_evidencias
             WHERE evidencia_id = :id
            """)
        .param("id", evidenceId)
        .query(
            (row, index) ->
                new StoredReceipt(
                    new EvidenceReceipt(
                        evidenceId,
                        row.getString("storage_key"),
                        row.getString("sha256"),
                        row.getInt("tamanho_bytes"),
                        row.getObject("recebida_em", OffsetDateTime.class).toInstant(),
                        row.getObject("conexao_id", UUID.class)),
                    row.getObject("primeiro_aviso_em", OffsetDateTime.class).toInstant(),
                    row.getBoolean("resolved"),
                    row.getObject("alerta_sem_evento_id", UUID.class)))
        .optional();
  }

  @Override
  public void insertReceipt(EvidenceReceipt receipt) {
    jdbc.sql(
            """
            INSERT INTO avisos_evidencias
                (evidencia_id, storage_key, sha256, tamanho_bytes, recebida_em, conexao_id)
            VALUES (:id, :key, :hash, :size, :receivedAt, :connection)
            """)
        .param("id", receipt.evidenceId())
        .param("key", receipt.storageKey())
        .param("hash", receipt.sha256())
        .param("size", receipt.sizeBytes())
        .param("receivedAt", receipt.receivedAt().atOffset(ZoneOffset.UTC))
        .param("connection", receipt.connectionId())
        .update();
  }

  @Override
  public void recordOrigin(UUID evidenceId, UUID connectionId) {
    jdbc.sql(
            """
            UPDATE avisos_evidencias SET conexao_id = :connection, origem_pendente = FALSE
             WHERE evidencia_id = :id
            """)
        .param("id", evidenceId)
        .param("connection", connectionId)
        .update();
  }

  @Override
  public void reconcileReceipt(UUID evidenceId) {
    jdbc.sql(
            """
            UPDATE avisos_evidencias SET reconciliado_em = clock_timestamp(), origem_pendente = FALSE
             WHERE evidencia_id = :id
            """)
        .param("id", evidenceId)
        .update();
  }

  @Override
  public void rejectReceipt(UUID evidenceId, String reason) {
    jdbc.sql("UPDATE avisos_evidencias SET rejeicao = :reason WHERE evidencia_id = :id")
        .param("id", evidenceId)
        .param("reason", reason)
        .update();
  }

  @Override
  public void markOriginUnverified(UUID evidenceId) {
    jdbc.sql("UPDATE avisos_evidencias SET origem_pendente = TRUE WHERE evidencia_id = :id")
        .param("id", evidenceId)
        .update();
  }

  @Override
  public void recordMissingEventAlert(UUID evidenceId, UUID alertId) {
    jdbc.sql("UPDATE avisos_evidencias SET alerta_sem_evento_id = :alert WHERE evidencia_id = :id")
        .param("id", evidenceId)
        .param("alert", alertId)
        .update();
  }

  @Override
  public List<UUID> dueReceipts() {
    return jdbc.sql(
            """
            SELECT a.evidencia_id FROM avisos_evidencias a
             WHERE reconciliado_em IS NULL AND rejeicao IS NULL
               AND alerta_sem_evento_id IS NULL AND NOT origem_pendente
               AND primeiro_aviso_em <= CURRENT_TIMESTAMP - INTERVAL '10 minutes'
               AND NOT EXISTS (SELECT 1 FROM evidencias e WHERE e.id = a.evidencia_id)
             ORDER BY primeiro_aviso_em, a.evidencia_id
             LIMIT 100
            """)
        .query(UUID.class)
        .list();
  }

  @Override
  public List<PendingCheck> dueChecks(Instant now, PendingCheck after, int limit) {
    return jdbc.sql(
            """
            SELECT e.id, e.storage_key, s.finalizado_em
              FROM evidencias e
              JOIN eventos v ON v.id = e.evento_id
              JOIN conexoes c ON c.id = v.conexao_id
              JOIN participacoes p ON p.id = c.participacao_id
              JOIN sessoes_avaliacao s ON s.id = p.sessao_id
             WHERE s.status = 'finalizada' AND s.finalizado_em <= :now
               AND e.status_evidencia IN ('pendente', 'nao_recebida')
               AND ((e.status_evidencia = 'pendente'
                       AND s.finalizado_em <= :now - INTERVAL '10 minutes')
                    OR EXISTS (
                        SELECT 1 FROM avisos_evidencias a WHERE a.evidencia_id = e.id
                          AND a.reconciliado_em IS NULL AND a.rejeicao IS NULL
                    ))
               AND (CAST(:afterEnd AS TIMESTAMPTZ) IS NULL OR
                    (s.finalizado_em, e.id) > (CAST(:afterEnd AS TIMESTAMPTZ), CAST(:afterId AS UUID)))
             ORDER BY s.finalizado_em, e.id
             LIMIT :limit
            """)
        .param("now", now.atOffset(ZoneOffset.UTC))
        .param("afterEnd", after == null ? null : after.endedAt().atOffset(ZoneOffset.UTC))
        .param("afterId", after == null ? null : after.id())
        .param("limit", limit)
        .query(
            (row, index) ->
                new PendingCheck(
                    row.getObject("id", UUID.class),
                    row.getString("storage_key"),
                    row.getObject("finalizado_em", OffsetDateTime.class).toInstant()))
        .list();
  }

  @Override
  public boolean beforeSessionDeadline(UUID sessionId) {
    return jdbc.sql(
            """
            SELECT horario_limite > clock_timestamp()
              FROM sessoes_avaliacao WHERE id = :session
            """)
        .param("session", sessionId)
        .query(Boolean.class)
        .single();
  }

  @Override
  public boolean hasOnlyConnection(UUID participationId, UUID connectionId) {
    return jdbc.sql(
            """
            SELECT NOT EXISTS (
                SELECT 1 FROM conexoes WHERE participacao_id = :participation AND id <> :connection
            )
            """)
        .param("participation", participationId)
        .param("connection", connectionId)
        .query(Boolean.class)
        .single();
  }
}
