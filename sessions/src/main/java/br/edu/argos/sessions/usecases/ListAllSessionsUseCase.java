package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.ports.SessionFilter;
import br.edu.argos.sessions.ports.SessionStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Visão institucional da coordenação (RF-49, RN-11; SPEC-023, seção 7.2): sessões de todos os
 * professores, inclusive em andamento, só para leitura. O papel {@code coordenador} é conferido
 * pela matriz de rotas (SPEC-007), e a leitura não registra o usuário.
 */
@Service
public class ListAllSessionsUseCase {

  private final SessionStore sessions;
  private final SessionDetailsLoader details;

  ListAllSessionsUseCase(SessionStore sessions, SessionDetailsLoader details) {
    this.sessions = sessions;
    this.details = details;
  }

  /** Mesma página de {@link ListSessionsUseCase}, com o professor de cada sessão. */
  @Transactional(readOnly = true)
  public ListSessionsUseCase.Result execute(SessionFilter filter, int page, int size) {
    var found = sessions.findAll(filter, page, size);
    return new ListSessionsUseCase.Result(
        details.loadAll(found.items()),
        found.page(),
        found.size(),
        found.totalItems(),
        found.totalPages());
  }
}
