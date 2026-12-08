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
            SELECT evidencia_id FROM avisos_evidencias
             WHERE reconciliado_em IS NULL AND rejeicao IS NULL
               AND alerta_sem_evento_id IS NULL AND NOT origem_pendente
               AND primeiro_aviso_em <= CURRENT_TIMESTAMP - INTERVAL '10 minutes'
             ORDER BY primeiro_aviso_em, evidencia_id
             LIMIT 100
            """)
        .query(UUID.class)
        .list();
  }
}
