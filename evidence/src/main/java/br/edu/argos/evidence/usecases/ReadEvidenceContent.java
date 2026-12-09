package br.edu.argos.evidence.usecases;

import br.edu.argos.evidence.api.EvidenceContent;
import br.edu.argos.evidence.domain.EvidenceReceipt;
import br.edu.argos.evidence.ports.EvidenceFiles;
import br.edu.argos.evidence.ports.EvidenceStore;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
class ReadEvidenceContent implements EvidenceContent {

  private final EvidenceStore store;
  private final EvidenceFiles files;

  ReadEvidenceContent(EvidenceStore store, EvidenceFiles files) {
    this.store = store;
    this.files = files;
  }

  @Override
  public byte[] read(UUID evidenceId) {
    var evidence = store.find(evidenceId).orElseThrow(() -> new Unavailable(Reason.NOT_FOUND));
    switch (evidence.status()) {
      case recebida, recebida_com_atraso -> {
        var bytes = files.read(evidence.storageKey());
        var expectedSize = evidence.tamanhoBytes();
        if (bytes.length == 0
            || bytes.length > EvidenceReceipt.MAX_BYTES
            || (expectedSize != null && expectedSize != bytes.length)
            || !sha256(bytes).equals(evidence.sha256())) {
          throw new Unavailable(Reason.CORRUPT);
        }
        return bytes;
      }
      default -> throw new Unavailable(Reason.NOT_AVAILABLE);
    }
  }

  private static String sha256(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException unavailable) {
      throw new IllegalStateException("SHA-256 indisponível na JVM.", unavailable);
    }
  }
}
