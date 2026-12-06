package br.edu.argos.monitoring.domain.exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class MonitoringExceptionsSerializationTest {

  @Test
  void preservesErrorDetailsAfterSerialization() throws IOException, ClassNotFoundException {
    var delay = Duration.ofSeconds(10);
    var overloaded = new BrokerOverloadedException(delay);
    var unavailable = new BrokerUnavailableException("Broker indisponível.", delay, null);
    var outsideWindow = new OccurrenceOutsideWindowException(List.of(0, 2));

    assertThat(((BrokerOverloadedException) roundTrip(overloaded)).retryAfter()).isEqualTo(delay);
    assertThat(((BrokerUnavailableException) roundTrip(unavailable)).retryAfter()).isEqualTo(delay);
    assertThat(((OccurrenceOutsideWindowException) roundTrip(outsideWindow)).indexes())
        .containsExactly(0, 2);
  }

  private static Object roundTrip(RuntimeException exception)
      throws IOException, ClassNotFoundException {
    var bytes = new ByteArrayOutputStream();
    try (var output = new ObjectOutputStream(bytes)) {
      output.writeObject(exception);
    }
    try (var input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
      return input.readObject();
    }
  }
}
