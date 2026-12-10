package br.edu.argos.presets.usecases;

import br.edu.argos.presets.domain.exceptions.PresetNotFoundException;
import br.edu.argos.presets.ports.PresetStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cópia de um preset para o usuário, com a origem registrada (RN-20). */
@Service
public class CopyPresetUseCase {

  private final PresetStore presets;
  private final PresetPreconditions preconditions;
  private final PresetDetailsLoader details;

  CopyPresetUseCase(
      PresetStore presets, PresetPreconditions preconditions, PresetDetailsLoader details) {
    this.presets = presets;
    this.preconditions = preconditions;
    this.details = details;
  }

  @Transactional
  public PresetDetails execute(UUID id) {
    var author = preconditions.currentAuthor();
    var original = presets.findAvailable(id).orElseThrow(() -> new PresetNotFoundException(id));
    var copy = original.copyFor(author.id(), PresetClock.now());
    presets.save(copy);
    return details.load(copy, author.id());
  }
}
