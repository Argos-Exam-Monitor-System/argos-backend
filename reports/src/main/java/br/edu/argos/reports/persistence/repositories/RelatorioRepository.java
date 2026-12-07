package br.edu.argos.reports.persistence.repositories;

import br.edu.argos.reports.persistence.entities.Relatorio;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RelatorioRepository extends JpaRepository<Relatorio, UUID> {

  /** {@code SELECT … FOR UPDATE}: a mesma trava da reserva de geração (V5). */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from Relatorio r where r.id = :id")
  Optional<Relatorio> findForUpdate(@Param("id") UUID id);

  List<Relatorio> findAllBySessaoIdOrderBySolicitadoEmDescIdDesc(UUID sessaoId);
}
