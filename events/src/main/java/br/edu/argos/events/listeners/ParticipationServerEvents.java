package br.edu.argos.events.listeners;

import br.edu.argos.events.domain.ServerEvent;
import br.edu.argos.events.ports.ServerEventStore;
import br.edu.argos.participation.api.ParticipanteSaiu;
import br.edu.argos.participation.api.UsuarioWindowsDivergente;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Eventos do servidor da participação (SPEC-013, seções 7.4 e 7.6). O ouvinte é síncrono e grava na
 * transação do pedido ou da saída (P-02): se a gravação falhar, a operação inteira falha, e o
 * alerta não se perde.
 */
@Component
class ParticipationServerEvents {

  private final ServerEventStore store;

  ParticipationServerEvents(ServerEventStore store) {
    this.store = store;
  }

  @EventListener
  void on(UsuarioWindowsDivergente event) {
    store.save(
        ServerEvent.windowsUserMismatch(
            event.connectionId(), event.windowsUser(), event.detectedAt()));
  }

  @EventListener
  void on(ParticipanteSaiu event) {
    store.save(ServerEvent.participantLeft(event.connectionId(), event.leftAt()));
  }
}
