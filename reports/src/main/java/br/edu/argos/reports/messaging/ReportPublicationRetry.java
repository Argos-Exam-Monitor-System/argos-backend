package br.edu.argos.reports.messaging;

import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.events.core.TargetEventPublication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Reenvia os pedidos que não chegaram ao broker (SPEC-022, Q-13): a cada {@code
 * argos.reports.publication-retry-interval} (padrão de 30 s), as publicações incompletas de {@link
 * ReportRequestPublisher} com mais de {@code argos.reports.publication-retry-age} (padrão de 30 s).
 * Só as deste ouvinte: as dos outros módulos seguem as regras deles. Sem o registro de publicações
 * (profile {@code test}), não faz nada.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class ReportPublicationRetry {

  private final ObjectProvider<IncompleteEventPublications> publications;
  private final Duration minAge;

  ReportPublicationRetry(
      ObjectProvider<IncompleteEventPublications> publications,
      @Value("${argos.reports.publication-retry-age:PT30S}") Duration minAge) {
    this.publications = publications;
    this.minAge = minAge;
  }

  @Scheduled(
      fixedDelayString = "${argos.reports.publication-retry-interval:PT30S}",
      initialDelayString = "${argos.reports.publication-retry-interval:PT30S}")
  void resubmit() {
    publications.ifAvailable(
        incomplete ->
            incomplete.resubmitIncompletePublications(
                ResubmissionOptions.defaults()
                    .withMinAge(minAge)
                    .withFilter(
                        publication ->
                            publication instanceof TargetEventPublication target
                                && ReportRequestPublisher.ID.equals(
                                    target.getTargetIdentifier().getValue()))));
  }
}
