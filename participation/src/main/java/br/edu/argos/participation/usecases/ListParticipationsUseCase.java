package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.exceptions.ParticipationNotFoundException;
import br.edu.argos.participation.ports.ParticipationStore;
import br.edu.argos.sessions.api.SessionDirectory;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pedidos e participantes da sessão, com computador e situação inicial (RF-20, RF-41; CT-026). O
 * acesso do professor dono e do coordenador é verificado antes, pela matriz da SPEC-007.
 */
@Service
public class ListParticipationsUseCase {

  private final SessionDirectory sessions;
  private final ParticipationStore store;
  private final ParticipationDetailsLoader details;

  ListParticipationsUseCase(
      SessionDirectory sessions, ParticipationStore store, ParticipationDetailsLoader details) {
    this.sessions = sessions;
    this.store = store;
    this.details = details;
  }

  @Transactional(readOnly = true)
  public List<ParticipationDetails> execute(UUID sessionId) {
    if (sessions.findSession(sessionId).isEmpty()) {
      throw new ParticipationNotFoundException();
    }
    return details.loadAll(store.findBySession(sessionId));
  }
}
