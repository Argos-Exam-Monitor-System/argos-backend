package br.edu.argos.reports.usecases;

import br.edu.argos.reports.domain.ReportStatus;
import br.edu.argos.reports.domain.exceptions.ReportFileCorruptedException;
import br.edu.argos.reports.domain.exceptions.ReportNotFoundException;
import br.edu.argos.reports.domain.exceptions.ReportNotReadyException;
import br.edu.argos.reports.ports.ReportFiles;
import br.edu.argos.reports.ports.ReportStore;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;

/**
 * PDF do relatório pronto (RF-47; SPEC-022, seção 7.5, Q-06). A API lê o objeto no MinIO e confere
 * o SHA-256 com o gravado antes de enviar o primeiro byte; a dashboard nunca acessa o MinIO.
 */
@Service
public class DownloadReportUseCase {

  private static final Logger LOG = LoggerFactory.getLogger(DownloadReportUseCase.class);

  private final ReportStore reports;
  private final ReportFiles files;
  private final long maxBytes;

  DownloadReportUseCase(
      ReportStore reports,
      ReportFiles files,
      @Value("${argos.reports.max-download-size:50MB}") DataSize maxSize) {
    this.reports = reports;
    this.files = files;
    this.maxBytes = maxSize.toBytes();
  }

  public byte[] execute(UUID reportId) {
    var report = reports.find(reportId).orElseThrow(ReportNotFoundException::new);
    if (report.status() != ReportStatus.READY || report.pdf() == null) {
      throw new ReportNotReadyException();
    }
    var bytes = files.read(report.pdf().storageKey(), maxBytes);
    if (!sha256(bytes).equals(report.pdf().sha256())) {
      LOG.error("O PDF do relatório {} não confere com o SHA-256 gravado.", reportId);
      throw new ReportFileCorruptedException("O PDF não confere com o SHA-256 gravado.");
    }
    return bytes;
  }

  private static String sha256(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible);
    }
  }
}
