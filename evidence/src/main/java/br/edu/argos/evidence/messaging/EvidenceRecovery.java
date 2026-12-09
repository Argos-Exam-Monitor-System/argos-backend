package br.edu.argos.evidence.messaging;

import br.edu.argos.evidence.ports.EvidenceStore;
import br.edu.argos.evidence.usecases.ReconcileEvidence;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.events.core.TargetEventPublication;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class EvidenceRecovery {

  private static final Logger LOG = LoggerFactory.getLogger(EvidenceRecovery.class);
  private final ObjectProvider<IncompleteEventPublications> publications;
  private final EvidenceStore store;
  private final ReconcileEvidence evidence;

  EvidenceRecovery(
      ObjectProvider<IncompleteEventPublications> publications,
      EvidenceStore store,
      ReconcileEvidence evidence) {
    this.publications = publications;
    this.store = store;
    this.evidence = evidence;
  }

  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  void resubmit() {
    publications.ifAvailable(
        incomplete ->
            incomplete.resubmitIncompletePublications(
                ResubmissionOptions.defaults()
                    .withMinAge(Duration.ofSeconds(30))
                    .withFilter(
                        publication ->
                            publication instanceof TargetEventPublication target
                                && PrintListener.ID.equals(
                                    target.getTargetIdentifier().getValue()))));
  }

  @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
  void checkMissingEvents() {
    if (publications.getIfAvailable() == null) {
      return;
    }
    for (var evidenceId : store.dueReceipts()) {
      try {
        evidence.checkMissingEvent(evidenceId);
      } catch (RuntimeException failure) {
        LOG.warn(
            "Falha ao verificar aviso {} ({}).", evidenceId, failure.getClass().getSimpleName());
      }
    }
  }
}
