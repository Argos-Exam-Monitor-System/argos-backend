package br.edu.argos.monitoring.listeners;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import br.edu.argos.monitoring.domain.ServerEvent;
import br.edu.argos.monitoring.ports.ServerEventStore;
import br.edu.argos.participation.api.ParticipanteRetirado;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

class ParticipationRemovalEventTest {
  @Test
  void removalIsAnInformationalServerEventAndNamesTheTeacher() {
    var store = mock(ServerEventStore.class);
    var event =
        new ParticipanteRetirado(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            Instant.parse("2026-12-11T12:00:00Z"),
            UUID.randomUUID());

    new ParticipationServerEvents(store, mock(ApplicationEventPublisher.class)).on(event);

    var saved = ArgumentCaptor.forClass(ServerEvent.class);
    verify(store).save(saved.capture());
    assertThat(saved.getValue().type()).isEqualTo("participant_removed");
    assertThat(saved.getValue().isAlert()).isFalse();
    assertThat(saved.getValue().connectionId()).isEqualTo(event.connectionId());
    assertThat(saved.getValue().data()).contains(event.removedBy().toString());
  }
}
