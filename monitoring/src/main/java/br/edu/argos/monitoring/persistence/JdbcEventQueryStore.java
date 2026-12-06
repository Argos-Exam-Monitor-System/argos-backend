package br.edu.argos.monitoring.persistence;

import br.edu.argos.monitoring.api.SessionEvents;
import br.edu.argos.monitoring.api.SessionEvents.Classification;
import br.edu.argos.monitoring.api.SessionEvents.Details;
import br.edu.argos.monitoring.api.SessionEvents.Filter;
import br.edu.argos.monitoring.api.SessionEvents.Origin;
import br.edu.argos.monitoring.ports.EventQueryStore;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Consulta e marcação dos eventos em {@code eventos} (SPEC-018, seções 7.5 e 7.6). A consulta por
 * conexões usa o índice único {@code (conexao_id, numero_sequencia)}.
 */
@Repository
class JdbcEventQueryStore implements EventQueryStore {

  private static final String COLUMNS =
      "id, conexao_id, origem::text AS origem, numero_sequencia, tipo_evento,"
          + " classificacao::text AS classificacao, item_blacklist, blacklist_versao,"
          + " dados_evento::text AS dados_evento, ocorrido_em, recebido_em,"
          + " divergencia_classificacao, evidencia_id, evidencia_sha256, analisado_em,"
          + " analisado_por_id";

  /** Conta como alerta (015-P-06). */
  private static final String COUNTS_AS_ALERT =
      "(classificacao = 'alerta' OR divergencia_classificacao)";

  /** Ordem da 015-Q-11, com o id para a paginação ser estável. */
  private static final String ORDER =
      " ORDER BY recebido_em, ocorrido_em, numero_sequencia NULLS LAST, id";

  private final JdbcClient jdbc;

  JdbcEventQueryStore(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<Details> find(UUID eventId) {
    return jdbc.sql("SELECT " + COLUMNS + " FROM eventos WHERE id = :id")
        .param("id", eventId)
        .query(JdbcEventQueryStore::details)
        .optional();
  }

  @Override
  public SessionEvents.Page list(
      Collection<UUID> connectionIds, Filter filter, int page, int size) {
    if (connectionIds.isEmpty()) {
      return new SessionEvents.Page(List.of(), 0);
    }
    var conditions = new ArrayList<String>();
    conditions.add("conexao_id IN (:connections)");
    if (filter.countsAsAlert() != null) {
      conditions.add(filter.countsAsAlert() ? COUNTS_AS_ALERT : "NOT " + COUNTS_AS_ALERT);
    }
    if (filter.reviewed() != null) {
      conditions.add(COUNTS_AS_ALERT);
      conditions.add(filter.reviewed() ? "analisado_em IS NOT NULL" : "analisado_em IS NULL");
    }
    var where = " WHERE " + String.join(" AND ", conditions);
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("connections", List.copyOf(connectionIds));
    var total =
        jdbc.sql("SELECT count(*) FROM eventos" + where).params(params).query(Long.class).single();
    params.put("limit", size);
    params.put("offset", (long) page * size);
    var items =
        jdbc.sql(
                "SELECT "
                    + COLUMNS
                    + " FROM eventos"
                    + where
                    + ORDER
                    + " LIMIT :limit OFFSET :offset")
            .params(params)
            .query(JdbcEventQueryStore::details)
            .list();
    return new SessionEvents.Page(items, total);
  }

  @Override
  public boolean markReviewed(UUID eventId, UUID reviewerId, Instant reviewedAt) {
    return jdbc.sql(
                "UPDATE eventos SET analisado_em = :at, analisado_por_id = :reviewer"
                    + " WHERE id = :id AND analisado_em IS NULL AND "
                    + COUNTS_AS_ALERT)
            .param("at", reviewedAt.atOffset(ZoneOffset.UTC))
            .param("reviewer", reviewerId)
            .param("id", eventId)
            .update()
        == 1;
  }

  private static Details details(ResultSet row, int rowNum) throws SQLException {
    return new Details(
        row.getObject("id", UUID.class),
        row.getObject("conexao_id", UUID.class),
        "servidor".equals(row.getString("origem")) ? Origin.SERVER : Origin.CLIENT,
        row.getObject("numero_sequencia", Long.class),
        row.getString("tipo_evento"),
        "alerta".equals(row.getString("classificacao"))
            ? Classification.ALERT
            : Classification.RECORD,
        row.getString("item_blacklist"),
        row.getObject("blacklist_versao", Integer.class),
        row.getString("dados_evento"),
        instant(row, "ocorrido_em"),
        instant(row, "recebido_em"),
        row.getBoolean("divergencia_classificacao"),
        row.getObject("evidencia_id", UUID.class),
        row.getString("evidencia_sha256"),
        instant(row, "analisado_em"),
        row.getObject("analisado_por_id", UUID.class));
  }

  private static Instant instant(ResultSet row, String column) throws SQLException {
    var value = row.getObject(column, OffsetDateTime.class);
    return value == null ? null : value.toInstant();
  }
}
