package br.edu.argos.presets.ports;

import br.edu.argos.presets.domain.Preset;
import java.util.Optional;
import java.util.UUID;

/** Armazenamento dos presets e dos seus itens. */
public interface PresetStore {

  /**
   * Página de presets não excluídos, com os itens, por nome e id (SPEC-030). Página além do fim vem
   * vazia, com o total real.
   */
  PresetPage findAvailable(PresetFilter filter, int page, int size);

  /** Preset não excluído, com os itens. */
  Optional<Preset> findAvailable(UUID id);

  /** Grava o preset; num preset existente, os itens gravados passam a ser exatamente os dele. */
  void save(Preset preset);
}
