package br.edu.argos.realtime.http.stream;

import br.edu.argos.realtime.http.mappers.RealtimeHttpMapper;
import br.edu.argos.realtime.ports.DashboardPublisher;
import br.edu.argos.realtime.usecases.DashboardUpdate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Inscrições abertas nos streams das sessões, em memória (SPEC-018, seções 7.2 e 7.4, Q-05 e Q-06):
 * vale para uma instância da API (INF-I1). Cada atualização vira o mesmo texto JSON para todas as
 * inscrições da sessão. O stream termina no {@code exp} do token (P-03), pelo tempo limite do
 * próprio {@link SseEmitter}.
 */
@Component
public class SessionStreamHub implements DashboardPublisher, DisposableBean {

  static final String CONNECTED = " connected";
  static final String KEEP_ALIVE = " keep-alive";

  /** Sem {@code exp} no token, o stream fica aberto até o cliente fechar. */
  private static final long NO_TIMEOUT = 0L;

  private final ConcurrentHashMap<UUID, Set<Subscription>> subscriptions =
      new ConcurrentHashMap<>();
  private final RealtimeHttpMapper mapper;
  private final int capacity;
  private final Clock clock;

  @Autowired
  SessionStreamHub(
      RealtimeHttpMapper mapper, @Value("${argos.realtime.queue-capacity:1000}") int capacity) {
    this(mapper, capacity, Clock.systemUTC());
  }

  SessionStreamHub(RealtimeHttpMapper mapper, int capacity, Clock clock) {
    this.mapper = mapper;
    this.capacity = capacity;
    this.clock = clock;
  }

  /** Abre uma inscrição e envia o comentário inicial (Q-03). */
  public SseEmitter open(UUID sessionId, Optional<Instant> expiresAt) {
    var emitter = new SseEmitter(timeout(expiresAt));
    var subscription = new Subscription(sessionId, emitter, capacity, this::remove);
    subscriptions.compute(
        sessionId,
        (id, open) -> {
          var set = open == null ? ConcurrentHashMap.<Subscription>newKeySet() : open;
          set.add(subscription);
          return set;
        });
    subscription.offer(Subscription.Frame.comment(CONNECTED));
    subscription.start();
    return emitter;
  }

  @Override
  public boolean hasSubscribers(UUID sessionId) {
    var open = subscriptions.get(sessionId);
    return open != null && !open.isEmpty();
  }

  @Override
  public void publish(UUID sessionId, DashboardUpdate update) {
    var open = subscriptions.get(sessionId);
    if (open == null || open.isEmpty()) {
      return;
    }
    var message = mapper.toMessage(update);
    var frame =
        Subscription.Frame.message(
            message.name(), UUID.randomUUID().toString(), mapper.toJson(message.data()));
    open.forEach(subscription -> subscription.offer(frame));
  }

  /** Comentário {@code : keep-alive} em todas as inscrições (issue #18). */
  public void keepAlive() {
    var frame = Subscription.Frame.comment(KEEP_ALIVE);
    subscriptions.values().forEach(open -> open.forEach(subscription -> subscription.offer(frame)));
  }

  int count(UUID sessionId) {
    var open = subscriptions.get(sessionId);
    return open == null ? 0 : open.size();
  }

  /** Encerra os streams no desligamento, para a dashboard reabrir em outra instância. */
  @Override
  public void destroy() {
    subscriptions.values().forEach(open -> Set.copyOf(open).forEach(s -> s.close(true)));
  }

  private void remove(Subscription subscription) {
    subscriptions.computeIfPresent(
        subscription.sessionId(),
        (id, open) -> {
          open.remove(subscription);
          return open.isEmpty() ? null : open;
        });
  }

  private long timeout(Optional<Instant> expiresAt) {
    return expiresAt
        .map(at -> Math.max(1L, Duration.between(clock.instant(), at).toMillis()))
        .orElse(NO_TIMEOUT);
  }
}
