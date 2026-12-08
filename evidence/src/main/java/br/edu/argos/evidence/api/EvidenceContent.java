package br.edu.argos.evidence.api;

import java.util.UUID;

/** Leitura de conteúdo após a autorização HTTP para o recurso EVIDENCE. */
public interface EvidenceContent {

  byte[] read(UUID evidenceId);

  enum Reason {
    NOT_FOUND,
    NOT_AVAILABLE,
    CORRUPT,
    STORAGE_UNAVAILABLE
  }

  class Unavailable extends RuntimeException {

    private final Reason reason;

    public Unavailable(Reason reason) {
      this.reason = reason;
    }

    public Reason reason() {
      return reason;
    }
  }
}
