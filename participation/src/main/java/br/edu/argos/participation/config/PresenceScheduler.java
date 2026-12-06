package br.edu.argos.participation.config;

import br.edu.argos.participation.usecases.DetectDisconnectionsUseCase;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Detecta conexões sem heartbeat a cada {@code argos.participation.presence-check-interval} (padrão
 * de 1 s), começando {@code argos.participation.presence-initial-delay} (padrão de 15 s) depois da
 * subida, para que a API recém-reiniciada espere o heartbeat dos clientes (SPEC-014, Q-14).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class PresenceScheduler {

  private final DetectDisconnectionsUseCase detect;

  PresenceScheduler(DetectDisconnectionsUseCase detect) {
    this.detect = detect;
  }

  @Scheduled(
      initialDelayString = "${argos.participation.presence-initial-delay:PT15S}",
      fixedDelayString = "${argos.participation.presence-check-interval:PT1S}")
  void detectDisconnections() {
    detect.execute(Instant.now().truncatedTo(ChronoUnit.MICROS));
  }
}
