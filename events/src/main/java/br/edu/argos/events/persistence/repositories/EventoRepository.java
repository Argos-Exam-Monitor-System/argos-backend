package br.edu.argos.events.persistence.repositories;

import br.edu.argos.events.persistence.entities.Evento;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoRepository extends JpaRepository<Evento, UUID> {}
