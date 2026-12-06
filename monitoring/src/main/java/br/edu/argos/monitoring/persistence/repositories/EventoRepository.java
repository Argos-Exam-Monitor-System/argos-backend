package br.edu.argos.monitoring.persistence.repositories;

import br.edu.argos.monitoring.persistence.entities.Evento;
import br.edu.argos.monitoring.persistence.entities.TipoClassificacaoEvento;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoRepository extends JpaRepository<Evento, UUID> {
  List<Evento> findByConexaoIdIn(Collection<UUID> connectionIds);

  List<Evento> findByConexaoIdInAndClassificacao(
      Collection<UUID> connectionIds, TipoClassificacaoEvento classification);
}
