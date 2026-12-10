package br.edu.argos.sessions.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Consulta a referências de sessões pelos outros módulos. */
public interface SessionDirectory {

  /** Vazio quando a sessão não existe. */
  Optional<SessionView> findSession(UUID sessionId);

  /** IDs de sessões cujo título contém o trecho literal, ignorando maiúsculas e minúsculas. */
  List<UUID> findIdsByTitle(String title);

  /** Títulos das sessões encontradas entre os IDs solicitados. */
  Map<UUID, String> findTitlesByIds(Collection<UUID> ids);
}
