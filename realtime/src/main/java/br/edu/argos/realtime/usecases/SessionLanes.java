package br.edu.argos.realtime.usecases;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Executa as tarefas de cada sessão em ordem, uma de cada vez, em threads virtuais (SPEC-018, seção
 * 7.4, Q-05). Sessões diferentes andam em paralelo. Quem envia nunca espera: o consumidor da fila e
 * a requisição que publicou o evento seguem na hora.
 */
@Component
public class SessionLanes {

  private static final Logger LOG = LoggerFactory.getLogger(SessionLanes.class);

  private final Executor executor;
  private final Map<UUID, ArrayDeque<Runnable>> lanes = new HashMap<>();

  public SessionLanes() {
    this(Executors.newVirtualThreadPerTaskExecutor());
  }

  SessionLanes(Executor executor) {
    this.executor = executor;
  }

  public void submit(UUID sessionId, Runnable task) {
    synchronized (lanes) {
      var lane = lanes.get(sessionId);
      if (lane != null) {
        lane.add(task);
        return;
      }
      lane = new ArrayDeque<>();
      lane.add(task);
      lanes.put(sessionId, lane);
    }
    executor.execute(() -> drain(sessionId));
  }

  private void drain(UUID sessionId) {
    while (true) {
      Runnable next;
      synchronized (lanes) {
        var lane = lanes.get(sessionId);
        next = lane.poll();
        if (next == null) {
          lanes.remove(sessionId);
          return;
        }
      }
      try {
        next.run();
      } catch (RuntimeException exception) {
        LOG.warn("Falha ao montar atualização do stream da sessão {}.", sessionId, exception);
      }
    }
  }
}
