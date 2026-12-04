package br.edu.argos.presets.ports;

import br.edu.argos.presets.domain.Preset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Armazenamento dos presets e dos seus itens. */
public interface PresetStore {

  /** Presets não excluídos de todos os autores, com os itens. */
  List<Preset> findAllAvailable();

  /** Preset não excluído, com os itens. */
  Optional<Preset> findAvailable(UUID id);

  /** Grava o preset; num preset existente, os itens gravados passam a ser exatamente os dele. */
  void save(Preset preset);
}
