package br.edu.argos.reports.ports;

/** Leitura do PDF no bucket de relatórios do MinIO (SPEC-022, seção 7.5, Q-06 e Q-07). */
public interface ReportFiles {

  /**
   * Bytes do objeto.
   *
   * @throws br.edu.argos.reports.domain.exceptions.ReportFileUnavailableException MinIO fora do ar
   *     ou sem configuração
   * @throws br.edu.argos.reports.domain.exceptions.ReportFileCorruptedException objeto ausente ou
   *     maior que {@code maxBytes}
   */
  byte[] read(String storageKey, long maxBytes);
}
