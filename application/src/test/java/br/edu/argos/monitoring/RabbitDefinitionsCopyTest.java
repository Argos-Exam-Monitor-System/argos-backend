package br.edu.argos.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.support.TestBroker;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

/**
 * A topologia dos testes é a do argos-infra (SPEC-015, Q-12): a cópia do {@code definitions.json} é
 * byte a byte a do commit cf1fbe7. Se o argos-infra mudar o arquivo, a cópia e o hash mudam juntos,
 * no mesmo PR.
 */
class RabbitDefinitionsCopyTest {

  @Test
  void isTheSameFileAsTheInfrastructure() throws Exception {
    var bytes = new ClassPathResource(TestBroker.DEFINITIONS).getContentAsByteArray();

    assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)))
        .isEqualTo(TestBroker.DEFINITIONS_SHA256);
  }

  @Test
  void eventQueueIsAQuorumQueueWithTwoRedeliveriesAndADlq() throws Exception {
    var definitions =
        JsonMapper.builder()
            .build()
            .readTree(new ClassPathResource(TestBroker.DEFINITIONS).getContentAsByteArray());
    var queue =
        definitions
            .path("queues")
            .valueStream()
            .filter(node -> node.path("name").asString().equals(TestBroker.QUEUE))
            .findFirst()
            .orElseThrow();

    assertThat(definitions.path("users").isEmpty()).isTrue();
    assertThat(queue.path("arguments").path("x-queue-type").asString()).isEqualTo("quorum");
    assertThat(queue.path("arguments").path("x-delivery-limit").asInt()).isEqualTo(2);
    assertThat(queue.path("arguments").path("x-dead-letter-exchange").asString())
        .isEqualTo("argos.dlx");
    assertThat(queue.path("arguments").path("x-dead-letter-routing-key").asString())
        .isEqualTo(TestBroker.DLQ);
  }
}
