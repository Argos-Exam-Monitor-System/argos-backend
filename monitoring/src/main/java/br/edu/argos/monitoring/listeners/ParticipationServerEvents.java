package br.edu.argos.monitoring.listeners;

import br.edu.argos.monitoring.domain.ServerEvent;
import br.edu.argos.monitoring.ports.ServerEventStore;
import br.edu.argos.monitoring.usecases.MonitoringAlerts;
import br.edu.argos.participation.api.ChaveHmacEntregue;
import br.edu.argos.participation.api.ConexaoSimultanea;
import br.edu.argos.participation.api.ParticipanteDesconectado;
import br.edu.argos.participation.api.ParticipanteReconectado;
import br.edu.argos.participation.api.ParticipanteRetirado;
import br.edu.argos.participation.api.ParticipanteSaiu;
import br.edu.argos.participation.api.SequenciaRegredida;
import br.edu.argos.participation.api.TrocaDeComputadorAutorizada;
import br.edu.argos.participation.api.UsuarioWindowsDivergente;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Eventos do servidor da participação (SPEC-013, seções 7.4 e 7.6; SPEC-014, seções 7.5 e 7.6;
 * SPEC-015, seção 7.9; SPEC-028, seções 7.5 e 7.7). O ouvinte é síncrono e grava na transação do
 * pedido, da saída, do heartbeat ou da desconexão (SPEC-013, P-02): se a gravação falhar, a
 * operação inteira falha, e o alerta não se perde. Os alertas também saem como {@code AlertaGerado}
 * (SPEC-015, Q-09), e os registros como {@code RegistroGravado} (SPEC-018, Q-08).
 */
@Component
class ParticipationServerEvents {

  private final ServerEventStore store;
  private final ApplicationEventPublisher events;

  ParticipationServerEvents(ServerEventStore store, ApplicationEventPublisher events) {
    this.store = store;
    this.events = events;
  }

  @EventListener
  void on(UsuarioWindowsDivergente event) {
    save(
        ServerEvent.windowsUserMismatch(
            event.connectionId(), event.windowsUser(), event.detectedAt()),
        event.sessionId(),
        event.participationId());
  }

  @EventListener
  void on(ParticipanteSaiu event) {
    save(
        ServerEvent.participantLeft(event.connectionId(), event.leftAt()),
        event.sessionId(),
        event.participationId());
  }

  @EventListener
  void on(ParticipanteRetirado event) {
    save(
        ServerEvent.participantRemoved(event.connectionId(), event.removedBy(), event.removedAt()),
        event.sessionId(),
        event.participationId());
  }

  @EventListener
  void on(ParticipanteDesconectado event) {
    save(
        ServerEvent.participantDisconnected(
            event.connectionId(), event.lastSeenAt(), event.disconnectedAt()),
        event.sessionId(),
        event.participationId());
  }

  @EventListener
  void on(ParticipanteReconectado event) {
    save(
        ServerEvent.participantReconnected(event.connectionId(), event.reconnectedAt()),
        event.sessionId(),
        event.participationId());
  }

  @EventListener
  void on(ChaveHmacEntregue event) {
    save(
        ServerEvent.hmacKeyReissued(
            event.deliveryId(), event.connectionId(), event.fromSequence(), event.deliveredAt()),
        event.sessionId(),
        event.participationId());
  }

  /** Recuo da última sequência no heartbeat (CT-097; SPEC-015, Q-10). */
  @EventListener
  void on(SequenciaRegredida event) {
    save(
        ServerEvent.sequenceRegressed(
            event.connectionId(),
            event.previousLastSequence(),
            event.reportedLastSequence(),
            event.detectedAt()),
        event.sessionId(),
        event.participationId());
  }

  /** Troca de computador autorizada (API-Q-04; SPEC-028, Q-04). */
  @EventListener
  void on(TrocaDeComputadorAutorizada event) {
    save(
        ServerEvent.computerSwitchAuthorized(
            event.connectionId(), event.previousConnectionId(), event.authorizedAt()),
        event.sessionId(),
        event.participationId());
  }

  /** Conexão simultânea (CT-052; SPEC-028, Q-06). */
  @EventListener
  void on(ConexaoSimultanea event) {
    save(
        ServerEvent.simultaneousConnection(
            event.connectionId(), event.otherConnectionId(), event.detectedAt()),
        event.sessionId(),
        event.participationId());
  }

  private void save(ServerEvent event, UUID sessionId, UUID participationId) {
    store.save(event);
    events.publishEvent(MonitoringAlerts.stored(event, sessionId, participationId));
  }
}
