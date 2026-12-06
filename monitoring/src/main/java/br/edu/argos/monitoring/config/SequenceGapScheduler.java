package br.edu.argos.monitoring.config;

import br.edu.argos.monitoring.usecases.DetectSequenceGapsUseCase;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Confere as lacunas de sequência a cada {@code argos.monitoring.gap-check-interval} (padrão de 10
 * s; SPEC-015, P-04). A primeira rodada também espera esse intervalo, para não consultar o banco na
 * subida.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class SequenceGapScheduler {

  private static final Logger LOG = LoggerFactory.getLogger(SequenceGapScheduler.class);

  private final DetectSequenceGapsUseCase detect;

  SequenceGapScheduler(DetectSequenceGapsUseCase detect) {
    this.detect = detect;
  }

  @Scheduled(
      initialDelayString = "${argos.monitoring.gap-check-interval:PT10S}",
      fixedDelayString = "${argos.monitoring.gap-check-interval:PT10S}")
  void detectGaps() {
    try {
      detect.execute(Instant.now().truncatedTo(ChronoUnit.MICROS));
    } catch (RuntimeException failure) {
      LOG.warn("Conferência das lacunas falhou ({}).", failure.getClass().getSimpleName());
    }
  }
}
