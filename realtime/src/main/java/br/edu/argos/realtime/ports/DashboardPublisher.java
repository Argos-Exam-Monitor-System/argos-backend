package br.edu.argos.realtime.ports;

import br.edu.argos.realtime.usecases.DashboardUpdate;
import java.util.UUID;

/** Entrega das atualizações às inscrições abertas do stream (SPEC-018, seção 7.4). */
public interface DashboardPublisher {

  /** Há ao menos uma inscrição aberta na sessão; sem nenhuma, a atualização nem é montada. */
  boolean hasSubscribers(UUID sessionId);

  /** Enfileira a atualização em cada inscrição da sessão, sem bloquear quem chama. */
  void publish(UUID sessionId, DashboardUpdate update);
}
