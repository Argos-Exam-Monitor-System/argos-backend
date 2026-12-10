package br.edu.argos.presets.usecases;

import br.edu.argos.presets.domain.CatalogItem;
import br.edu.argos.presets.ports.CatalogStore;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta do catálogo de itens de blacklist (RF-07, CT-008). */
@Service
public class ListCatalogUseCase {

  private final CatalogStore catalog;

  ListCatalogUseCase(CatalogStore catalog) {
    this.catalog = catalog;
  }

  @Transactional(readOnly = true)
  public List<CatalogItem> execute() {
    return catalog.findAllActive();
  }
}
