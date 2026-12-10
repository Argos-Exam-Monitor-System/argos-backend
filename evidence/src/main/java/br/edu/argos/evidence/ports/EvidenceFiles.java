package br.edu.argos.evidence.ports;

import java.time.Instant;

public interface EvidenceFiles {

  byte[] read(String key);

  Inspection inspect(String key);

  sealed interface Inspection permits Found, Unconfirmed {}

  record Found(String sha256, int sizeBytes, Instant lastModified) implements Inspection {}

  enum Unconfirmed implements Inspection {
    ABSENT,
    FORBIDDEN,
    INCONCLUSIVE,
    UNAVAILABLE
  }
}
