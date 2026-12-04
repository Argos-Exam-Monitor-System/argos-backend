package br.edu.argos.presets.usecases;

import br.edu.argos.presets.ports.PresetStore;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Presets de todos os autores, sem os excluídos (RF-09, CT-010, CT-110). */
@Service
public class ListPresetsUseCase {

  private final PresetStore presets;
  private final PresetDetailsLoader details;

  ListPresetsUseCase(PresetStore presets, PresetDetailsLoader details) {
    this.presets = presets;
    this.details = details;
  }

  @Transactional(readOnly = true)
  public List<PresetDetails> execute() {
    return details.loadAll(presets.findAllAvailable());
  }
}
