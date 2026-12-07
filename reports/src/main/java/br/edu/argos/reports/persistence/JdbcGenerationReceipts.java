package br.edu.argos.reports.persistence;

import br.edu.argos.reports.domain.PdfFile;
import br.edu.argos.reports.ports.GenerationReceipts;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Lê a reserva de geração da V5 ({@code 0612-reservas}) para a conferência do recibo (SPEC-022,
 * seção 7.7, P-02). Só leitura; a reserva continua sendo escrita pelas rotas internas da T48.
 */
@Component
class JdbcGenerationReceipts implements GenerationReceipts {

  private final JdbcTemplate jdbc;

  JdbcGenerationReceipts(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<Reservation> find(UUID reportId) {
    return jdbc
        .query(
            """
            SELECT finalizacao_id, chave_definitiva, sha256, paginas, recibo, versao_definitiva
            FROM reservas_geracao_relatorio
            WHERE report_id = ?
            """,
            (rs, index) -> {
              var finalization = rs.getObject("finalizacao_id", UUID.class);
              var pdf =
                  finalization == null
                      ? null
                      : new PdfFile(
                          rs.getString("chave_definitiva"),
                          rs.getString("sha256"),
                          rs.getInt("paginas"));
              return new Reservation(
                  finalization != null,
                  rs.getObject("recibo", UUID.class),
                  rs.getString("versao_definitiva") != null,
                  pdf);
            },
            reportId)
        .stream()
        .findFirst();
  }
}
