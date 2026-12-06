package br.edu.argos.monitoring.persistence;

import br.edu.argos.monitoring.domain.ClientEvent;
import br.edu.argos.monitoring.domain.EventClassification;
import br.edu.argos.monitoring.domain.SequenceGap;
import br.edu.argos.monitoring.domain.ServerEvent;
import br.edu.argos.monitoring.domain.integrity.KeyDelivery;
import br.edu.argos.monitoring.ports.ClientEventStore;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Eventos do cliente na tabela {@code eventos} da T06, com a V4 (SPEC-015, seções 7.7 a 7.9). A
 * gravação usa {@code ON CONFLICT DO NOTHING} sem alvo, que cobre a chave primária ({@code id} do
 * cliente) e {@code uq_eventos_conexao_sequencia} (B8; RNF-07). O SQL é direto porque o JPA não tem
 * {@code ON CONFLICT}.
 */
@Repository
class JdbcClientEventStore implements ClientEventStore {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String EVENT_COLUMNS =
      "id, conexao_id, numero_sequencia, ocorrido_em, tipo_evento,"
          + " classificacao::text AS classificacao, item_blacklist, blacklist_versao,"
          + " dados_evento::text AS dados_evento, assinatura, evidencia_id, evidencia_sha256";

  private final JdbcClient jdbc;

  JdbcClientEventStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void lockConnection(UUID connectionId) {
    jdbc.sql("SELECT pg_advisory_xact_lock(:key)")
        .param(
            "key", connectionId.getMostSignificantBits() ^ connectionId.getLeastSignificantBits())
        .query((RowCallbackHandler) row -> {});
  }

  @Override
  public boolean insert(ClientEvent event, Instant receivedAt, boolean divergence) {
    var inserted =
        jdbc.sql(
                """
                INSERT INTO eventos (id, conexao_id, numero_sequencia, origem, tipo_evento,
                    classificacao, item_blacklist, blacklist_versao, dados_evento, ocorrido_em,
                    recebido_em, assinatura, divergencia_classificacao, evidencia_id,
                    evidencia_sha256)
                VALUES (:id, :connection, :sequence, 'cliente', :type,
                    CAST(:classification AS tipo_classificacao_evento), :item, :version,
                    CAST(:data AS json), :occurredAt, :receivedAt, :hmac, :divergence,
                    :evidenceId, :evidenceSha256)
                ON CONFLICT DO NOTHING
                """)
            .param("id", event.id())
            .param("connection", event.connectionId())
            .param("sequence", event.sequence())
            .param("type", event.type())
            .param("classification", classification(event.classification()))
            .param("item", event.blacklistItem())
            .param("version", event.blacklistVersion())
            .param("data", JSON.writeValueAsString(event.data()))
            // Microssegundos, como no PostgreSQL: o arredondamento não muda o segundo (Q-14).
            .param("occurredAt", timestamp(event.occurredAt().truncatedTo(ChronoUnit.MICROS)))
            .param("receivedAt", timestamp(receivedAt))
            .param("hmac", event.hmac())
            .param("divergence", divergence)
            .param("evidenceId", event.evidenceId())
            .param("evidenceSha256", event.evidenceSha256())
            .update();
    return inserted == 1;
  }

  @Override
  public boolean exists(UUID eventId) {
    return jdbc.sql("SELECT EXISTS (SELECT 1 FROM eventos WHERE id = :id)")
        .param("id", eventId)
        .query(Boolean.class)
        .single();
  }

  @Override
  public Optional<UUID> findIdBySequence(UUID connectionId, long sequence) {
    return jdbc.sql(
            "SELECT id FROM eventos WHERE conexao_id = :connection AND numero_sequencia = :sequence")
        .param("connection", connectionId)
        .param("sequence", sequence)
        .query(UUID.class)
        .optional();
  }

  @Override
  public Map<Long, ClientEvent> findBySequences(UUID connectionId, Collection<Long> sequences) {
    var found = new LinkedHashMap<Long, ClientEvent>();
    if (sequences.isEmpty()) {
      return found;
    }
    jdbc.sql(
            "SELECT "
                + EVENT_COLUMNS
                + " FROM eventos WHERE conexao_id = :connection AND origem = 'cliente'"
                + " AND numero_sequencia IN (:sequences) ORDER BY numero_sequencia")
        .param("connection", connectionId)
        .param("sequences", Set.copyOf(sequences))
        .query(JdbcClientEventStore::clientEvent)
        .list()
        .forEach(event -> found.put(event.sequence(), event));
    return found;
  }

  @Override
  public List<KeyDelivery> findKeyDeliveries(UUID connectionId) {
    return jdbc.sql(
            "SELECT id, (dados_evento->>'from_sequence')::bigint AS from_sequence, ocorrido_em"
                + " FROM eventos WHERE conexao_id = :connection AND origem = 'servidor'"
                + " AND tipo_evento = :type")
        .param("connection", connectionId)
        .param("type", ServerEvent.HMAC_KEY_REISSUED)
        .query(
            (row, number) ->
                new KeyDelivery(
                    row.getObject("id", UUID.class),
                    row.getLong("from_sequence"),
                    instant(row, "ocorrido_em")))
        .list();
  }

  @Override
  public boolean hasReuseAlert(UUID connectionId, UUID rejectedEventId) {
    return jdbc.sql(
            "SELECT EXISTS (SELECT 1 FROM eventos WHERE conexao_id = :connection"
                + " AND origem = 'servidor' AND tipo_evento = :type"
                + " AND dados_evento->>'reason' = :reason"
                + " AND dados_evento->>'rejected_event_id' = :rejected)")
        .param("connection", connectionId)
        .param("type", ServerEvent.EVENT_CHAIN_BROKEN)
        .param("reason", ServerEvent.SEQUENCE_REUSED)
        .param("rejected", rejectedEventId.toString())
        .query(Boolean.class)
        .single();
  }

  @Override
  public List<SequenceGap> findGaps(UUID connectionId) {
    return jdbc.sql(
            """
            SELECT previous + 1 AS missing_from, sequence - 1 AS missing_to
            FROM (SELECT numero_sequencia AS sequence,
                         LAG(numero_sequencia, 1, 0::bigint)
                             OVER (ORDER BY numero_sequencia) AS previous
                  FROM eventos WHERE conexao_id = :connection AND origem = 'cliente') received
            WHERE sequence > previous + 1
            ORDER BY missing_from
            """)
        .param("connection", connectionId)
        .query(
            (row, number) ->
                new SequenceGap(row.getLong("missing_from"), row.getLong("missing_to")))
        .list();
  }

  @Override
  public List<SequenceGap> findReportedGaps(UUID connectionId) {
    return jdbc.sql(
            "SELECT (dados_evento->>'missing_from')::bigint AS missing_from,"
                + " (dados_evento->>'missing_to')::bigint AS missing_to FROM eventos"
                + " WHERE conexao_id = :connection AND origem = 'servidor' AND tipo_evento = :type"
                + " AND dados_evento->>'reason' = :reason")
        .param("connection", connectionId)
        .param("type", ServerEvent.EVENT_CHAIN_BROKEN)
        .param("reason", ServerEvent.SEQUENCE_GAP)
        .query(
            (row, number) ->
                new SequenceGap(row.getLong("missing_from"), row.getLong("missing_to")))
        .list();
  }

  @Override
  public Set<UUID> findConnectionsReceivingSince(Instant since) {
    return new HashSet<>(
        jdbc.sql(
                "SELECT DISTINCT conexao_id FROM eventos WHERE origem = 'cliente'"
                    + " AND recebido_em >= :since")
            .param("since", timestamp(since))
            .query(UUID.class)
            .list());
  }

  private static ClientEvent clientEvent(ResultSet row, int number) throws SQLException {
    var version = row.getObject("blacklist_versao", Integer.class);
    return new ClientEvent(
        row.getObject("id", UUID.class),
        row.getObject("conexao_id", UUID.class),
        row.getLong("numero_sequencia"),
        instant(row, "ocorrido_em"),
        row.getString("tipo_evento"),
        "alerta".equals(row.getString("classificacao"))
            ? EventClassification.ALERT
            : EventClassification.RECORD,
        row.getString("item_blacklist"),
        version,
        data(row.getString("dados_evento")),
        row.getString("assinatura"),
        row.getObject("evidencia_id", UUID.class),
        row.getString("evidencia_sha256"));
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> data(String json) {
    return JSON.readValue(json, Map.class);
  }

  private static String classification(EventClassification classification) {
    return classification == EventClassification.ALERT ? "alerta" : "registro";
  }

  private static OffsetDateTime timestamp(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }

  private static Instant instant(ResultSet row, String column) throws SQLException {
    return row.getObject(column, OffsetDateTime.class).toInstant();
  }
}
