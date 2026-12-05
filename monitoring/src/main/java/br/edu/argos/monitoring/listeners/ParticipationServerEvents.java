package br.edu.argos.monitoring.listeners;

import br.edu.argos.monitoring.domain.ServerEvent;
import br.edu.argos.monitoring.ports.ServerEventStore;
import br.edu.argos.participation.api.ChaveHmacEntregue;
import br.edu.argos.participation.api.ParticipanteDesconectado;
import br.edu.argos.participation.api.ParticipanteReconectado;
import br.edu.argos.participation.api.ParticipanteSaiu;
import br.edu.argos.participation.api.UsuarioWindowsDivergente;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Eventos do servidor da participação (SPEC-013, seções 7.4 e 7.6; SPEC-014, seções 7.5 e 7.6). O
 * ouvinte é síncrono e grava na transação do pedido, da saída, do heartbeat ou da desconexão
 * (SPEC-013, P-02): se a gravação falhar, a operação inteira falha, e o alerta não se perde.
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

  @EventListener
  void on(ParticipanteDesconectado event) {
    store.save(
        ServerEvent.participantDisconnected(
            event.connectionId(), event.lastSeenAt(), event.disconnectedAt()));
  }

  @EventListener
  void on(ParticipanteReconectado event) {
    store.save(ServerEvent.participantReconnected(event.connectionId(), event.reconnectedAt()));
  }

  @EventListener
  void on(ChaveHmacEntregue event) {
    store.save(
        ServerEvent.hmacKeyReissued(
            event.deliveryId(), event.connectionId(), event.fromSequence(), event.deliveredAt()));
  }
}
