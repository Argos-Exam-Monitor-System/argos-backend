package br.edu.argos.evidence.usecases;

import br.edu.argos.evidence.domain.EvidenceReceipt;
import br.edu.argos.evidence.domain.InvalidEvidenceReceipt;
import br.edu.argos.evidence.persistence.entities.Evidencia;
import br.edu.argos.evidence.persistence.entities.StatusEvidencia;
import br.edu.argos.evidence.ports.EvidenceStore;
import br.edu.argos.monitoring.api.EvidenceAlerts;
import br.edu.argos.monitoring.api.EvidenceEventDirectory;
import br.edu.argos.monitoring.api.EvidenceEventDirectory.Scope;
import br.edu.argos.monitoring.api.PrintRegistrado;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReconcileEvidence {

  private static final Logger LOG = LoggerFactory.getLogger(ReconcileEvidence.class);
  private static final Duration TEN_MINUTES = Duration.ofMinutes(10);
  private final EvidenceStore store;
  private final EvidenceEventDirectory events;
  private final EvidenceAlerts alerts;

  ReconcileEvidence(EvidenceStore store, EvidenceEventDirectory events, EvidenceAlerts alerts) {
    this.store = store;
    this.events = events;
    this.alerts = alerts;
  }

  @Transactional
  public void onPrint(PrintRegistrado print) {
    var id = print.evidenceId();
    store.lock(id);
    var evidence = register(print);
    if (evidence == null) {
      LOG.warn("O evento {} tentou reutilizar um vínculo de evidência.", print.eventId());
      return;
    }
    store
        .findReceipt(id)
        .filter(stored -> !stored.resolved())
        .ifPresent(stored -> reconcileEarlyReceipt(print, evidence, stored.receipt()));
  }

  @Transactional
  public void onReceipt(EvidenceReceipt receipt, UUID sessionId, UUID participationId) {
    var id = receipt.evidenceId();
    store.lock(id);
    var existing = store.findReceipt(id).orElse(null);
    var enriching =
        existing != null
            && existing.receipt().connectionId() == null
            && receipt.connectionId() != null;
    if (existing != null) {
      checkDuplicate(existing.receipt(), receipt);
      if (existing.resolved() && !enriching) {
        return;
      }
      if (existing.receipt().connectionId() != null) {
        receipt = existing.receipt();
      }
    }
    if (!events.hasParticipation(sessionId, participationId)) {
      throw new InvalidEvidenceReceipt("Participação fora da sessão da chave.");
    }
    if (receipt.connectionId() != null && verifiedScope(receipt) == null) {
      throw new InvalidEvidenceReceipt("Conexão fora da sessão e participação da chave.");
    }
    var prints = events.findPrints(id);
    if (prints.size() > 1 || (!prints.isEmpty() && !receipt.matches(prints.getFirst()))) {
      throw new InvalidEvidenceReceipt("Vínculo de evidência conflitante.");
    }
    if (existing != null && existing.resolved()) {
      if (!prints.isEmpty()) {
        store.recordOrigin(id, receipt.connectionId());
      }
      return;
    }
    if (existing == null) {
      store.insertReceipt(receipt);
    } else if (enriching) {
      store.recordOrigin(id, receipt.connectionId());
    }
    if (!prints.isEmpty()) {
      var print = prints.getFirst();
      var evidence = register(print);
      if (evidence == null) {
        throw new InvalidEvidenceReceipt("Vínculo de evidência já utilizado.");
      }
      reconcile(print, evidence, receipt);
    }
  }

  @Transactional
  public void checkMissingEvent(UUID id) {
    store.lock(id);
    var stored = store.findReceipt(id).orElseThrow();
    var now = store.now();
    if (stored.resolved()
        || stored.missingEventAlert() != null
        || now.isBefore(stored.firstSeenAt().plus(TEN_MINUTES))) {
      return;
    }
    var receipt = stored.receipt();
    var prints = events.findPrints(id);
    if (prints.size() > 1) {
      store.rejectReceipt(id, "evento_ambiguo");
      return;
    }
    if (!prints.isEmpty()) {
      var print = prints.getFirst();
      var evidence = register(print);
      if (evidence == null) {
        store.rejectReceipt(id, "vinculo_conflitante");
      } else {
        reconcileEarlyReceipt(print, evidence, receipt);
      }
      return;
    }
    var scope = verifiedScope(receipt);
    if (scope == null) {
      store.markOriginUnverified(id);
      LOG.warn("Aviso da evidência {} continua sem evento e sem conexão comprovável.", id);
      return;
    }
    store.recordMissingEventAlert(id, alerts.eventMissing(scope, id, now));
  }

  private Evidencia register(PrintRegistrado print) {
    var id = print.evidenceId();
    var key = EvidenceReceipt.key(print.sessionId(), print.participationId(), id);
    var existing = store.find(id);
    if (existing.isPresent()) {
      var evidence = existing.orElseThrow();
      return evidence.eventoId().equals(print.eventId())
              && evidence.sha256().equals(print.evidenceSha256())
              && evidence.storageKey().equals(key)
          ? evidence
          : null;
    }
    if (store.hasEvidenceForEvent(print.eventId())) {
      return null;
    }
    var evidence = new Evidencia(id, print.eventId(), print.evidenceSha256(), key, store.now());
    store.insert(evidence);
    return evidence;
  }

  private void reconcileEarlyReceipt(
      PrintRegistrado print, Evidencia evidence, EvidenceReceipt receipt) {
    if (!receipt.matches(print)) {
      store.rejectReceipt(receipt.evidenceId(), "vinculo_conflitante");
      return;
    }
    reconcile(print, evidence, receipt);
  }

  private void reconcile(PrintRegistrado print, Evidencia evidence, EvidenceReceipt receipt) {
    if (evidence.status() != StatusEvidencia.pendente) {
      store.reconcileReceipt(receipt.evidenceId());
      return;
    }
    var end = events.lockSessionEnd(print.sessionId());
    var status = StatusEvidencia.recebida;
    if (end.isPresent() && receipt.receivedAt().isAfter(end.orElseThrow())) {
      var endedAt = end.orElseThrow();
      if (!print.occurredAt().isBefore(endedAt)
          || receipt.receivedAt().isAfter(endedAt.plus(TEN_MINUTES))) {
        store.rejectReceipt(receipt.evidenceId(), "fora_da_janela");
        return;
      }
      status = StatusEvidencia.recebida_com_atraso;
    }
    if (!evidence.sha256().equals(receipt.sha256())) {
      status = StatusEvidencia.inconsistente;
      alerts.inconsistent(print, store.now());
    }
    evidence.aplicar(status, receipt.sizeBytes(), receipt.receivedAt());
    store.reconcileReceipt(receipt.evidenceId());
  }

  private Scope verifiedScope(EvidenceReceipt receipt) {
    if (receipt.connectionId() == null) {
      return null;
    }
    return events
        .findConnection(receipt.connectionId())
        .filter(
            scope ->
                receipt
                    .storageKey()
                    .equals(
                        EvidenceReceipt.key(
                            scope.sessionId(), scope.participationId(), receipt.evidenceId())))
        .orElse(null);
  }

  private static void checkDuplicate(EvidenceReceipt stored, EvidenceReceipt incoming) {
    if (!stored.sameUpload(incoming)
        || (stored.connectionId() != null
            && incoming.connectionId() != null
            && !stored.connectionId().equals(incoming.connectionId()))) {
      throw new InvalidEvidenceReceipt("Aviso conflitante para a mesma evidência.");
    }
  }
}
