package br.edu.argos.presets.usecases;

import br.edu.argos.auth.api.UserDirectory;
import br.edu.argos.auth.api.UserSummary;
import br.edu.argos.presets.domain.PresetDraft;
import br.edu.argos.presets.domain.exceptions.UnknownCatalogItemsException;
import br.edu.argos.presets.domain.exceptions.UnregisteredUserException;
import br.edu.argos.presets.ports.CatalogStore;
import java.util.ArrayList;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/** Verificações comuns às operações de escrita: o autor e os itens do catálogo. */
@Component
class PresetPreconditions {

  private final UserDirectory users;
  private final CatalogStore catalog;

  PresetPreconditions(UserDirectory users, CatalogStore catalog) {
    this.users = users;
    this.catalog = catalog;
  }

  /** Usuário da requisição, registrado como autor (SPEC-010, seção 7.4). */
  UserSummary currentAuthor() {
    return users.registerCurrentUser().orElseThrow(UnregisteredUserException::new);
  }

  /** Todo item de catálogo informado existe e está ativo. */
  void requireKnownCatalogItems(PresetDraft draft) {
    var ids =
        draft.items().stream()
            .map(PresetDraft.ItemDraft::catalogItemId)
            .filter(Objects::nonNull)
            .distinct()
            .toList();
    if (ids.isEmpty()) {
      return;
    }
    var active = catalog.findActiveByIds(ids);
    var unknown =
        IntStream.range(0, draft.items().size())
            .filter(
                index -> {
                  var catalogItemId = draft.items().get(index).catalogItemId();
                  return catalogItemId != null && !active.containsKey(catalogItemId);
                })
            .boxed()
            .collect(Collectors.toCollection(ArrayList::new));
    if (!unknown.isEmpty()) {
      throw new UnknownCatalogItemsException(unknown);
    }
  }
}
