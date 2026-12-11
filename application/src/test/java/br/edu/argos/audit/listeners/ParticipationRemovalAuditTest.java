package br.edu.argos.audit.listeners;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import br.edu.argos.audit.persistence.AuditRepository;
import br.edu.argos.audit.persistence.entities.Auditoria;
import br.edu.argos.participation.api.ParticipanteRetirado;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ParticipationRemovalAuditTest {
  @Test
  void recordsTheTeacherAsActorRatherThanTheParticipant() {
    var store = mock(AuditRepository.class);
    var event =
        new ParticipanteRetirado(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            Instant.parse("2026-12-11T12:00:00Z"),
            UUID.randomUUID());

    new AuditListeners(store).on(event);

    var row = ArgumentCaptor.forClass(Auditoria.class);
    verify(store).append(row.capture());
    assertThat(row.getValue().id()).isEqualTo(event.eventId());
    assertThat(row.getValue().userId()).isEqualTo(event.removedBy());
    assertThat(row.getValue().entityId()).isEqualTo(event.participationId());
    assertThat(row.getValue().action()).isEqualTo("participation.removed");
    assertThat(row.getValue().detailsAsMap())
        .containsEntry("connection_id", event.connectionId().toString());
  }
}
