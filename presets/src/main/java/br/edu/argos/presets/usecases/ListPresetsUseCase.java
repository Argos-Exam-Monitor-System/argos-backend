package br.edu.argos.presets.usecases;

import br.edu.argos.presets.ports.PresetFilter;
import br.edu.argos.presets.ports.PresetStore;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Página de presets de todos os autores, sem os excluídos, com filtros (RF-09, CT-010, CT-110;
 * SPEC-030). A leitura não registra o usuário: quem ainda não tem registro não tem presets.
 */
@Service
public class ListPresetsUseCase {

  /** Página de presets com o autor e os itens de cada um. */
  public record Result(
      List<PresetDetails> items, int page, int size, long totalItems, int totalPages) {

    public Result {
      items = List.copyOf(items);
    }
  }

  private final PresetStore presets;
  private final PresetDetailsLoader details;

  ListPresetsUseCase(PresetStore presets, PresetDetailsLoader details) {
    this.presets = presets;
    this.details = details;
  }

  /**
   * @param nameContains trecho do nome; nulo ou vazio não filtra
   * @param author autoria em relação ao usuário do token; nulo não filtra
   * @param catalogItemId item do catálogo que o preset contém; nulo não filtra
   */
  @Transactional(readOnly = true)
  public Result execute(
      String nameContains,
      PresetFilter.AuthorFilter author,
      UUID catalogItemId,
      int page,
      int size) {
    var viewerId = details.currentUserId();
    var found =
        presets.findAvailable(
            new PresetFilter(nameContains, author, viewerId, catalogItemId), page, size);
    return new Result(
        details.loadAll(found.items(), viewerId),
        found.page(),
        found.size(),
        found.totalItems(),
        found.totalPages());
  }
}
