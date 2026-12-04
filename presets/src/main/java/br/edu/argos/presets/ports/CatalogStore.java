package br.edu.argos.presets.ports;

import br.edu.argos.presets.domain.CatalogItem;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Leitura do catálogo carregado por migração. */
public interface CatalogStore {

  /** Itens ativos, por categoria e nome. */
  List<CatalogItem> findAllActive();

  /** Itens ativos entre os ids pedidos. */
  Map<UUID, CatalogItem> findActiveByIds(Collection<UUID> ids);

  /** Itens entre os ids pedidos, ativos ou não, para exibir presets antigos. */
  Map<UUID, CatalogItem> findByIds(Collection<UUID> ids);
}
