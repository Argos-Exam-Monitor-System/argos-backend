package br.edu.argos.presets.usecases;

import br.edu.argos.presets.domain.exceptions.PresetNotFoundException;
import br.edu.argos.presets.ports.PresetStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta de um preset de qualquer autor (RF-09). O excluído não é encontrado (PD-08). */
@Service
public class GetPresetUseCase {

  private final PresetStore presets;
  private final PresetDetailsLoader details;

  GetPresetUseCase(PresetStore presets, PresetDetailsLoader details) {
    this.presets = presets;
    this.details = details;
  }

  @Transactional(readOnly = true)
  public PresetDetails execute(UUID id) {
    return details.load(
        presets.findAvailable(id).orElseThrow(() -> new PresetNotFoundException(id)),
        details.currentUserId());
  }
}
