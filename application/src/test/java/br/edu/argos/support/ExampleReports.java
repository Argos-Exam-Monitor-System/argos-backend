package br.edu.argos.support;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.reports.domain.PdfFile;
import br.edu.argos.reports.domain.Report;
import br.edu.argos.reports.domain.ReportStatus;
import br.edu.argos.reports.domain.ReportType;
import br.edu.argos.reports.ports.ReportFiles;
import br.edu.argos.reports.ports.ReportStore;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Relatório pronto de exemplo nos mocks de {@link WithoutDatabase}, da sessão do professor A
 * ({@link ExampleSessions}), para a regra de dono do relatório (SPEC-022, Q-12). O PDF é um texto
 * sintético. As regras do pedido, do consumo e do download são verificadas com PostgreSQL, RabbitMQ
 * e MinIO em {@code ReportsApiIntegrationTest}.
 */
public final class ExampleReports {

  /** Bytes sintéticos devolvidos pelo mock do MinIO. */
  public static final byte[] PDF =
      "%PDF-1.4\n% relatorio sintetico de exemplo\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);

  private ExampleReports() {}

  public static Report report() {
    return new Report(
        ExampleValues.REPORT,
        ExampleValues.SESSION,
        ExampleValues.PARTICIPATION,
        ReportType.INDIVIDUAL,
        ExampleValues.TEACHER,
        ExampleValues.at(ExampleValues.REPORT_REQUESTED_AT),
        ReportStatus.READY,
        ExampleValues.at(ExampleValues.REPORT_STARTED_AT),
        ExampleValues.at(ExampleValues.REPORT_GENERATED_AT),
        new PdfFile(
            "relatorios/" + ExampleValues.SESSION + "/" + ExampleValues.REPORT + ".pdf",
            sha256(PDF),
            1),
        null);
  }

  /** Configura os mocks; chamadas que o teste não faz não geram erro. */
  public static void stub(ReportStore reports, ReportFiles files) {
    var report = report();
    lenient().when(reports.find(ExampleValues.REPORT)).thenReturn(Optional.of(report));
    lenient().when(files.read(eq(report.pdf().storageKey()), anyLong())).thenReturn(PDF.clone());
  }

  static String sha256(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible);
    }
  }
}
