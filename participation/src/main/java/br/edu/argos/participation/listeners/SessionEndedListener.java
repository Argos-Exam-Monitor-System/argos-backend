package br.edu.argos.participation.listeners;

import br.edu.argos.participation.usecases.EndSessionParticipationsUseCase;
import br.edu.argos.sessions.api.SessaoEncerrada;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Ouve {@link SessaoEncerrada} depois do commit do encerramento, numa transação própria; a entrega
 * fica no registro de publicações do Spring Modulith e é repetida se falhar (SPEC-013, seção 7.9).
 */
@Component
class SessionEndedListener {

  private final EndSessionParticipationsUseCase endParticipations;

  SessionEndedListener(EndSessionParticipationsUseCase endParticipations) {
    this.endParticipations = endParticipations;
  }

  @ApplicationModuleListener
  void on(SessaoEncerrada event) {
    endParticipations.execute(event.sessionId(), event.endedAt());
  }
}
