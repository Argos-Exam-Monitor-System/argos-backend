package br.edu.argos.events.persistence;

import br.edu.argos.events.domain.EventClassification;
import br.edu.argos.events.domain.ServerEvent;
import br.edu.argos.events.persistence.entities.Evento;
import br.edu.argos.events.persistence.entities.TipoClassificacaoEvento;
import br.edu.argos.events.persistence.entities.TipoOrigemEvento;
import br.edu.argos.events.persistence.repositories.EventoRepository;
import br.edu.argos.events.ports.ServerEventStore;
import org.springframework.stereotype.Repository;

/** Eventos do servidor na tabela {@code eventos}: sem sequência, sem HMAC (PT-PD-01). */
@Repository
class JpaServerEventStore implements ServerEventStore {

  private final EventoRepository eventos;

  JpaServerEventStore(EventoRepository eventos) {
    this.eventos = eventos;
  }

  @Override
  public void save(ServerEvent event) {
    eventos.save(
        new Evento(
            event.id(),
            event.connectionId(),
            null,
            TipoOrigemEvento.servidor,
            event.type(),
            classification(event.classification()),
            event.data(),
            event.occurredAt(),
            event.occurredAt(),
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
