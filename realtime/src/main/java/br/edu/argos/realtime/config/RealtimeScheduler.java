package br.edu.argos.realtime.config;

import br.edu.argos.realtime.http.stream.SessionStreamHub;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Comentário {@code : keep-alive} a cada 15 s em todos os streams abertos (issue #18). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class RealtimeScheduler {

  private final SessionStreamHub hub;

  RealtimeScheduler(SessionStreamHub hub) {
    this.hub = hub;
  }

  @Scheduled(
      initialDelayString = "${argos.realtime.keep-alive:PT15S}",
      fixedRateString = "${argos.realtime.keep-alive:PT15S}")
  void keepAlive() {
    hub.keepAlive();
  }
}
