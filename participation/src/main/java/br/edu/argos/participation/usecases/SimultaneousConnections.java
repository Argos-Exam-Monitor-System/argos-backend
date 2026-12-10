package br.edu.argos.participation.usecases;

import br.edu.argos.participation.api.ConexaoSimultanea;
import br.edu.argos.participation.domain.Connection;
import br.edu.argos.participation.domain.Participation;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Conexão simultânea (RF-34, RN-19; CT-052; SPEC-028, seção 7.7, P-03 opção a, Q-06): uma conexão
 * da participação aprovada passou a dar sinal enquanto a outra conexão aberta da mesma participação
 * dava. Quem chama decide quando a conexão passou a dar sinal (criação da conexão que aguarda, ou
 * heartbeat mais de 15 s depois do sinal anterior); assim dois clientes que continuam mandando
 * heartbeat geram um alerta só.
 */
@Component
class SimultaneousConnections {

  private final ApplicationEventPublisher events;

  SimultaneousConnections(ApplicationEventPublisher events) {
    this.events = events;
  }

  /** Publica {@link ConexaoSimultanea} se a outra conexão dá sinal; devolve se publicou. */
  boolean check(Participation participation, Connection arriving, Connection other, Instant now) {
    if (!other.givesSignal(now)) {
      return false;
    }
    events.publishEvent(
        new ConexaoSimultanea(
            participation.id(),
            participation.sessionId(),
            participation.participantId(),
            arriving.id(),
            other.id(),
            now));
    return true;
  }
}
