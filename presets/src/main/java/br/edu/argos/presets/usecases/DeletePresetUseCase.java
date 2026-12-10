package br.edu.argos.presets.usecases;

import br.edu.argos.presets.domain.exceptions.PresetDeletionForbiddenException;
import br.edu.argos.presets.domain.exceptions.PresetNotFoundException;
import br.edu.argos.presets.ports.PresetStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Exclusão lógica do próprio preset (PD-08 do Plano v5.6, CT-110). O registro continua no banco, as
 * sessões que o usaram mantêm o vínculo e a cópia das regras, e ele sai das novas sessões.
 */
@Service
public class DeletePresetUseCase {

  private final PresetStore presets;
  private final PresetPreconditions preconditions;

  DeletePresetUseCase(PresetStore presets, PresetPreconditions preconditions) {
    this.presets = presets;
    this.preconditions = preconditions;
  }

  @Transactional
  public void execute(UUID id) {
    var author = preconditions.currentAuthor();
    var preset = presets.findAvailable(id).orElseThrow(() -> new PresetNotFoundException(id));
    if (!preset.isAuthoredBy(author.id())) {
      throw new PresetDeletionForbiddenException();
    }
    presets.save(preset.delete(PresetClock.now()));
  }
}
