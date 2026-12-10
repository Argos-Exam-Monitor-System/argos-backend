package br.edu.argos.reports;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.support.TestStorage;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/** A cópia do Dockerfile do MinIO é a mesma do argos-infra (SPEC-022, Q-14). */
class MinioDockerfileCopyTest {

  @Test
  void isTheSameFileAsTheInfrastructure() throws Exception {
    var bytes = new ClassPathResource(TestStorage.DOCKERFILE).getContentAsByteArray();

    assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)))
        .isEqualTo(TestStorage.DOCKERFILE_SHA256);
  }
}
