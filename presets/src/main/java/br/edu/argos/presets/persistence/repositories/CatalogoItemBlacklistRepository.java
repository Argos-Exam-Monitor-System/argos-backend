package br.edu.argos.presets.persistence.repositories;

import br.edu.argos.presets.persistence.entities.CatalogoItemBlacklist;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogoItemBlacklistRepository
    extends JpaRepository<CatalogoItemBlacklist, UUID> {

  /** A ordem da categoria é a do tipo enumerado: programa, site, extensão e sinal geral. */
  List<CatalogoItemBlacklist> findAllByAtivoTrueOrderByCategoriaAscNomeAsc();

  List<CatalogoItemBlacklist> findAllByIdInAndAtivoTrue(Collection<UUID> ids);
}
