package br.edu.argos.participation.usecases;

import br.edu.argos.participation.ports.ParticipationStore;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fim da sessão, pelo professor ou no horário-limite (RF-15, RN-07; SPEC-013, seção 7.9):
 * participações pendentes e aprovadas passam a encerradas e as conexões abertas são encerradas, no
 * instante do fim. Repetir não muda nada.
 */
@Service
public class EndSessionParticipationsUseCase {

  private final ParticipationStore store;

  EndSessionParticipationsUseCase(ParticipationStore store) {
    this.store = store;
  }

  @Transactional
  public void execute(UUID sessionId, Instant endedAt) {
    for (var participation : store.findOpenBySessionForUpdate(sessionId)) {
      store.save(participation.endWithSession(endedAt));
      for (var connection : store.findOpenConnections(participation.id())) {
        store.saveConnection(connection.close(endedAt));
      }
    }
  }
}
