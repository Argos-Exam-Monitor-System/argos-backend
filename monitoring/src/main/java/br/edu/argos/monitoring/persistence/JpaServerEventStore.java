package br.edu.argos.monitoring.persistence;

import br.edu.argos.monitoring.domain.EventClassification;
import br.edu.argos.monitoring.domain.ServerEvent;
import br.edu.argos.monitoring.persistence.entities.Evento;
import br.edu.argos.monitoring.persistence.entities.TipoClassificacaoEvento;
import br.edu.argos.monitoring.persistence.entities.TipoOrigemEvento;
import br.edu.argos.monitoring.persistence.repositories.EventoRepository;
import br.edu.argos.monitoring.ports.ServerEventStore;
import org.springframework.stereotype.Repository;

/** Eventos do servidor na tabela {@code eventos}: sem sequência, sem HMAC (PT-PD-01). */
@Repository
class JpaServerEventStore implements ServerEventStore {

  private final EventoRepository eventos;

  JpaServerEventStore(EventoRepository eventos) {
    this.eventos = eventos;
  }

  /**
   * Grava já no banco ({@code saveAndFlush}): no consumo dos lotes, as consultas por SQL da mesma
   * transação precisam enxergar o evento (SPEC-015).
   */
  @Override
  public void save(ServerEvent event) {
    eventos.saveAndFlush(
        new Evento(
            event.id(),
            event.connectionId(),
            null,
            TipoOrigemEvento.servidor,
            event.type(),
            classification(event.classification()),
            event.data(),
            event.occurredAt(),
            event.receivedAt(),
            null,
            false));
  }

  private static TipoClassificacaoEvento classification(EventClassification classification) {
    return switch (classification) {
      case RECORD -> TipoClassificacaoEvento.registro;
      case ALERT -> TipoClassificacaoEvento.alerta;
    };
  }
}
