package br.edu.argos.reports.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Referência do PDF gravado pelo Serviço de Relatórios (RNF-17): chave no bucket de relatórios,
 * SHA-256 em hex minúsculo e número de páginas ({@code api.relatorios.concluidos}).
 */
public record PdfFile(String storageKey, String sha256, int pages) {

  private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");

  public PdfFile {
    Objects.requireNonNull(storageKey, "storageKey");
    Objects.requireNonNull(sha256, "sha256");
    if (storageKey.isBlank() || storageKey.length() > 500) {
      throw new IllegalArgumentException("storageKey");
    }
    if (!SHA256.matcher(sha256).matches()) {
      throw new IllegalArgumentException("sha256");
    }
    if (pages <= 0) {
      throw new IllegalArgumentException("pages");
    }
  }
}
