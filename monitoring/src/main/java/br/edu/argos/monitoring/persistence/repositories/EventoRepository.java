package br.edu.argos.monitoring.persistence.repositories;

import br.edu.argos.monitoring.persistence.entities.Evento;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoRepository extends JpaRepository<Evento, UUID> {}
