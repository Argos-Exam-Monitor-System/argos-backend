package br.edu.argos.support;

import static org.mockito.Mockito.lenient;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.contract.common.ExampleValues;
import br.edu.argos.evidence.persistence.entities.Evidencia;
import br.edu.argos.evidence.persistence.entities.StatusEvidencia;
import br.edu.argos.evidence.ports.EvidenceFiles;
import br.edu.argos.evidence.ports.EvidenceStore;
import br.edu.argos.monitoring.api.EvidenceEventDirectory;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import javax.imageio.ImageIO;

public final class ExampleEvidence {

  private ExampleEvidence() {}

  public static byte[] jpeg() {
    try {
      var image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
      var output = new ByteArrayOutputStream();
      ImageIO.write(image, "jpeg", output);
      return output.toByteArray();
    } catch (IOException failure) {
      throw new IllegalStateException(failure);
    }
  }

  public static String sha256(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException failure) {
      throw new IllegalStateException(failure);
    }
  }

  public static void stub(
      EvidenceStore store,
      EvidenceFiles files,
      EvidenceEventDirectory events,
      UserDirectory users) {
    var id = ExampleValues.EVIDENCE;
    var event = UUID.randomUUID();
    var key =
        "sessoes/" + ExampleValues.SESSION + "/" + ExampleValues.PARTICIPATION + "/" + id + ".jpg";
    var jpeg = jpeg();
    var evidence = new Evidencia(id, event, sha256(jpeg), key, Instant.EPOCH);
    evidence.aplicar(StatusEvidencia.recebida, jpeg.length, Instant.EPOCH);
    lenient().when(store.find(id)).thenReturn(Optional.of(evidence));
    lenient().when(events.findTeacher(event)).thenReturn(Optional.of(ExampleValues.TEACHER));
    lenient()
        .when(users.findSubject(ExampleValues.TEACHER))
        .thenReturn(Optional.of(TestUsers.PROFESSOR_A));
    lenient().when(files.read(key)).thenReturn(jpeg);
  }
}
