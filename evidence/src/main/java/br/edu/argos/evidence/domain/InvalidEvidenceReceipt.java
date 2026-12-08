package br.edu.argos.evidence.domain;

/** Um novo envio do mesmo aviso não corrige o problema. */
public class InvalidEvidenceReceipt extends RuntimeException {

  public InvalidEvidenceReceipt(String reason) {
    super(reason);
  }
}
