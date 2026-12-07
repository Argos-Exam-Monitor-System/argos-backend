package br.edu.argos.reports.persistence;

import br.edu.argos.reports.domain.PdfFile;
import br.edu.argos.reports.domain.Report;
import br.edu.argos.reports.domain.ReportStatus;
import br.edu.argos.reports.domain.ReportType;
import br.edu.argos.reports.persistence.entities.Relatorio;
import br.edu.argos.reports.persistence.entities.StatusGeracaoRelatorio;
import br.edu.argos.reports.persistence.entities.TipoRelatorio;
import br.edu.argos.reports.persistence.repositories.RelatorioRepository;
import br.edu.argos.reports.ports.ReportStore;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** {@link ReportStore} sobre a tabela {@code relatorios} (SPEC-022, seção 7.9). */
@Component
class JpaReportStore implements ReportStore {

  private final RelatorioRepository repository;

  JpaReportStore(RelatorioRepository repository) {
    this.repository = repository;
  }

  @Override
  public void insert(Report report) {
    var entity =
        new Relatorio(
            report.id(),
            report.sessionId(),
            report.participationId(),
            report.type() == ReportType.GENERAL ? TipoRelatorio.geral : TipoRelatorio.individual,
            report.requestedBy(),
            status(report.status()),
            report.requestedAt());
    repository.saveAndFlush(entity);
  }

  @Override
  public Optional<Report> find(UUID reportId) {
    return repository.findById(reportId).map(JpaReportStore::toReport);
  }

  @Override
  public Optional<Report> findForUpdate(UUID reportId) {
    return repository.findForUpdate(reportId).map(JpaReportStore::toReport);
  }

  @Override
  public void update(Report report) {
    var entity = repository.findById(report.id()).orElseThrow();
    var pdf = report.pdf();
    entity.updateGeneration(
        status(report.status()),
        report.processingStartedAt(),
        report.generatedAt(),
        pdf == null ? null : pdf.storageKey(),
        pdf == null ? null : pdf.sha256(),
        pdf == null ? null : pdf.pages(),
        report.error());
    repository.flush();
  }

  @Override
  public List<Report> findBySession(UUID sessionId) {
    return repository.findAllBySessaoIdOrderBySolicitadoEmDescIdDesc(sessionId).stream()
        .map(JpaReportStore::toReport)
        .toList();
  }

  private static Report toReport(Relatorio entity) {
    var pdf =
        entity.getStorageKey() == null
            ? null
            : new PdfFile(entity.getStorageKey(), entity.getSha256(), entity.getPaginas());
    return new Report(
        entity.getId(),
        entity.getSessaoId(),
        entity.getParticipacaoId(),
        entity.getTipoRelatorio() == TipoRelatorio.geral
            ? ReportType.GENERAL
            : ReportType.INDIVIDUAL,
        entity.getSolicitadoPorId(),
        entity.getSolicitadoEm(),
        switch (entity.getStatusGeracao()) {
          case pendente -> ReportStatus.PENDING;
          case processando -> ReportStatus.PROCESSING;
          case pronto -> ReportStatus.READY;
          case falhou -> ReportStatus.FAILED;
        },
        entity.getProcessamentoIniciadoEm(),
        entity.getGeradoEm(),
        pdf,
        entity.getMensagemErro());
  }

  private static StatusGeracaoRelatorio status(ReportStatus status) {
    return switch (status) {
      case PENDING -> StatusGeracaoRelatorio.pendente;
      case PROCESSING -> StatusGeracaoRelatorio.processando;
      case READY -> StatusGeracaoRelatorio.pronto;
      case FAILED -> StatusGeracaoRelatorio.falhou;
    };
  }
}
