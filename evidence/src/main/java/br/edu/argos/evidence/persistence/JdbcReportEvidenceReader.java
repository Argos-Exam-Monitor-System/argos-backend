package br.edu.argos.evidence.persistence;

import br.edu.argos.evidence.api.ReportEvidenceReader;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcReportEvidenceReader implements ReportEvidenceReader {
  private final NamedParameterJdbcTemplate jdbc;

  JdbcReportEvidenceReader(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Map<UUID, Details> findReportEvidence(Collection<UUID> eventIds) {
    if (eventIds.isEmpty()) {
      return Map.of();
    }
    return jdbc.query(
        """
        SELECT evento_id, id, storage_key, sha256, status_evidencia
        FROM evidencias
        WHERE evento_id IN (:eventIds)
        """,
        Map.of("eventIds", eventIds),
        rs -> {
          var result = new HashMap<UUID, Details>();
          while (rs.next()) {
            var status =
                switch (rs.getString("status_evidencia")) {
                  case "pendente" -> Status.PENDING;
                  case "recebida" -> Status.RECEIVED;
                  case "recebida_com_atraso" -> Status.RECEIVED_LATE;
                  case "inconsistente" -> Status.INCONSISTENT;
                  case "nao_recebida" -> Status.NOT_RECEIVED;
                  default -> throw new IllegalStateException("Estado de evidência desconhecido.");
                };
            result.put(
                rs.getObject("evento_id", UUID.class),
                new Details(
                    rs.getObject("id", UUID.class),
                    rs.getString("storage_key"),
                    rs.getString("sha256"),
                    status));
          }
          return Map.copyOf(result);
        });
  }
}
