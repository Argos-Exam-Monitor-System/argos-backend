package br.edu.argos.presets.usecases;

import br.edu.argos.presets.domain.PresetDraft;
import br.edu.argos.presets.domain.exceptions.CopyNameUnchangedException;
import br.edu.argos.presets.domain.exceptions.PresetNotFoundException;
import br.edu.argos.presets.ports.PresetStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Edição de preset (RF-10, RN-20). O autor altera o próprio preset, sem efeito nas sessões já
 * criadas (CT-109). Os demais usuários recebem uma cópia com a edição e a origem registrada, e o
 * original fica inalterado (CT-011, CT-075, TRN-20). A cópia precisa de um nome diferente do
 * original, para não aparecer duplicada na lista (SPEC-030, P-03).
 */
@Service
public class EditPresetUseCase {

  private final PresetStore presets;
  private final PresetPreconditions preconditions;
  private final PresetDetailsLoader details;

  EditPresetUseCase(
      PresetStore presets, PresetPreconditions preconditions, PresetDetailsLoader details) {
    this.presets = presets;
    this.preconditions = preconditions;
    this.details = details;
  }

  /** Resultado da edição: o preset alterado ou a cópia criada. */
  public record Result(PresetDetails details, boolean copied) {}

  @Transactional
  public Result execute(UUID id, PresetDraft draft) {
    var author = preconditions.currentAuthor();
    var current = presets.findAvailable(id).orElseThrow(() -> new PresetNotFoundException(id));
    preconditions.requireKnownCatalogItems(draft);
    var now = PresetClock.now();
    var copied = !current.isAuthoredBy(author.id());
    if (copied && current.hasSameName(draft.name())) {
      throw new CopyNameUnchangedException();
    }
    var saved = copied ? current.copyEditedBy(author.id(), draft, now) : current.edit(draft, now);
    presets.save(saved);
    return new Result(details.load(saved, author.id()), copied);
  }
}
