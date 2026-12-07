package br.edu.argos.reports.ports;

import br.edu.argos.reports.domain.Report;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Gravação e leitura de {@code relatorios} (SPEC-022, seção 7.9). */
public interface ReportStore {

  void insert(Report report);

  Optional<Report> find(UUID reportId);

  /** {@code SELECT … FOR UPDATE}: trava a linha até o fim da transação, como a reserva (7.7). */
  Optional<Report> findForUpdate(UUID reportId);

  /** Grava o estado e os metadados da geração de um relatório já travado. */
  void update(Report report);

  /** Relatórios da sessão, do mais novo para o mais antigo (Q-04). */
  List<Report> findBySession(UUID sessionId);
}
