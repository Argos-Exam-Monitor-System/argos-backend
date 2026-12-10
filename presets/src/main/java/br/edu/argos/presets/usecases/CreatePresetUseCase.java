package br.edu.argos.presets.usecases;

import br.edu.argos.presets.domain.Preset;
import br.edu.argos.presets.domain.PresetDraft;
import br.edu.argos.presets.ports.PresetStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Criação de preset com itens do catálogo e itens livres (RF-08, CT-009, CT-076). */
@Service
public class CreatePresetUseCase {

  private final PresetStore presets;
  private final PresetPreconditions preconditions;
  private final PresetDetailsLoader details;

  CreatePresetUseCase(
      PresetStore presets, PresetPreconditions preconditions, PresetDetailsLoader details) {
    this.presets = presets;
    this.preconditions = preconditions;
    this.details = details;
  }

  @Transactional
  public PresetDetails execute(PresetDraft draft) {
    var author = preconditions.currentAuthor();
    preconditions.requireKnownCatalogItems(draft);
    var preset = Preset.create(author.id(), draft, PresetClock.now());
    presets.save(preset);
    return details.load(preset, author.id());
  }
}
