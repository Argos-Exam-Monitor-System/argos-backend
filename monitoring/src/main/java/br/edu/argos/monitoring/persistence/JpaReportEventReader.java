package br.edu.argos.monitoring.persistence;

import br.edu.argos.monitoring.api.ReportEventReader;
import br.edu.argos.monitoring.persistence.entities.Evento;
import br.edu.argos.monitoring.persistence.entities.TipoClassificacaoEvento;
import br.edu.argos.monitoring.persistence.repositories.EventoRepository;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class JpaReportEventReader implements ReportEventReader {
  private final EventoRepository events;

  JpaReportEventReader(EventoRepository events) {
    this.events = events;
  }

  @Override
  public List<Details> findReportEvents(Collection<UUID> connectionIds, boolean alertsOnly) {
    if (connectionIds.isEmpty()) {
      return List.of();
    }
    var found =
        alertsOnly
            ? events.findByConexaoIdInAndClassificacao(
                connectionIds, TipoClassificacaoEvento.alerta)
            : events.findByConexaoIdIn(connectionIds);
    return found.stream().map(Evento::reportDetails).toList();
  }
}
