package br.edu.argos.evidence.usecases;

import br.edu.argos.evidence.domain.EvidenceReceipt;
import br.edu.argos.evidence.domain.InvalidEvidenceReceipt;
import br.edu.argos.evidence.persistence.entities.Evidencia;
import br.edu.argos.evidence.persistence.entities.StatusEvidencia;
import br.edu.argos.evidence.ports.EvidenceFiles.Found;
import br.edu.argos.evidence.ports.EvidenceFiles.Inspection;
import br.edu.argos.evidence.ports.EvidenceFiles.Unconfirmed;
import br.edu.argos.evidence.ports.EvidenceStore;
import br.edu.argos.evidence.ports.EvidenceStore.PendingCheck;
import br.edu.argos.monitoring.api.EvidenceAlerts;
import br.edu.argos.monitoring.api.EvidenceEventDirectory;
import br.edu.argos.monitoring.api.EvidenceEventDirectory.Scope;
import br.edu.argos.monitoring.api.PrintRegistrado;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReconcileEvidence {

  private static final Logger LOG = LoggerFactory.getLogger(ReconcileEvidence.class);
  private static final Duration TEN_MINUTES = Duration.ofMinutes(10);
  private static final Duration OBJECT_RETENTION = Duration.ofDays(180);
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
    if (evidence.status() != StatusEvidencia.pendente
        && evidence.status() != StatusEvidencia.nao_recebida) {
      store.reconcileReceipt(receipt.evidenceId());
      return;
    }
    var end = events.lockSessionEnd(print.sessionId());
    if (evidence.status() == StatusEvidencia.nao_recebida
        || end.isPresent()
        || !store.beforeSessionDeadline(print.sessionId())) {
      // O aviso prova que o upload terminou antes do consumo. Quando o fim já passou
      // (inclusive se o agendador ainda não o gravou), o objeto precisa situar a gravação.
      return;
    }
    apply(
        print,
        evidence,
        StatusEvidencia.recebida,
        receipt.sha256(),
        receipt.sizeBytes(),
        receipt.receivedAt());
    store.reconcileReceipt(receipt.evidenceId());
  }

  @Transactional
  public CheckResult onInspection(
      PendingCheck candidate, Inspection inspection, Instant checkedAt) {
    var id = candidate.id();
    store.lock(id);
    var evidence = store.find(id).orElse(null);
    if (evidence == null
        || (evidence.status() != StatusEvidencia.pendente
            && evidence.status() != StatusEvidencia.nao_recebida)
        || !evidence.storageKey().equals(candidate.storageKey())) {
      return CheckResult.OBSOLETE;
    }
    var prints = events.findPrints(id);
    if (prints.size() != 1) {
      return CheckResult.INCONCLUSIVE;
    }
    var print = prints.getFirst();
    var end = events.lockSessionEnd(print.sessionId()).orElse(null);
    if (end == null || !end.equals(candidate.endedAt()) || checkedAt.isBefore(end)) {
      return CheckResult.OBSOLETE;
    }
    if (!evidence.eventoId().equals(print.eventId())
        || !evidence.sha256().equals(print.evidenceSha256())
        || !evidence
            .storageKey()
            .equals(EvidenceReceipt.key(print.sessionId(), print.participationId(), id))) {
      return CheckResult.INCONCLUSIVE;
    }
    var stored = store.findReceipt(id).orElse(null);
    if (checkedAt.isBefore(end.plus(TEN_MINUTES)) && stored == null) {
      return CheckResult.OBSOLETE;
    }
    if (inspection == Unconfirmed.ABSENT) {
      if (evidence.status() == StatusEvidencia.nao_recebida
          || stored != null
          || !checkedAt.isBefore(print.occurredAt().plus(OBJECT_RETENTION))) {
        return CheckResult.INCONCLUSIVE;
      }
      evidence.marcarNaoRecebida();
      return CheckResult.NOT_RECEIVED;
    }
    if (!(inspection instanceof Found found)) {
      return CheckResult.INCONCLUSIVE;
    }
    if (stored == null) {
      if (evidence.status() == StatusEvidencia.nao_recebida
          || !store.hasOnlyConnection(print.participationId(), print.connectionId())) {
        return CheckResult.INCONCLUSIVE;
      }
    } else if (stored.resolved()
        || !stored.receipt().matches(print)
        || !stored.receipt().sha256().equals(found.sha256())
        || stored.receipt().sizeBytes() != found.sizeBytes()
        || (stored.receipt().connectionId() == null
            && !store.hasOnlyConnection(print.participationId(), print.connectionId()))) {
      return CheckResult.INCONCLUSIVE;
    }

    var first = found.lastModified();
    // Last-Modified no protocolo HTTP identifica o segundo de conclusão.
    var exclusiveEnd = first.plusSeconds(1);
    if (first.isAfter(end.plus(TEN_MINUTES))) {
      if (stored != null) {
        store.rejectReceipt(id, "fora_da_janela");
      }
      return CheckResult.OUTSIDE_WINDOW;
    }
    StatusEvidencia status;
    if (!exclusiveEnd.isAfter(end)) {
      status = StatusEvidencia.recebida;
    } else if (first.isAfter(end) && !exclusiveEnd.isAfter(end.plus(TEN_MINUTES))) {
      if (!print.occurredAt().isBefore(end)) {
        if (stored != null) {
          store.rejectReceipt(id, "fora_da_janela");
        }
        return CheckResult.OUTSIDE_WINDOW;
      }
      status = StatusEvidencia.recebida_com_atraso;
    } else {
      return CheckResult.INCONCLUSIVE;
    }
    var applied = apply(print, evidence, status, found.sha256(), found.sizeBytes(), first);
    if (stored != null) {
      store.reconcileReceipt(id);
    }
    return switch (applied) {
      case recebida -> CheckResult.RECEIVED;
      case recebida_com_atraso -> CheckResult.RECEIVED_LATE;
      case inconsistente -> CheckResult.INCONSISTENT;
      default -> throw new IllegalStateException("Estado inválido após conferência.");
    };
  }

  private StatusEvidencia apply(
      PrintRegistrado print,
      Evidencia evidence,
      StatusEvidencia status,
      String sha256,
      int size,
      Instant receivedAt) {
    if (!evidence.sha256().equals(sha256)) {
      status = StatusEvidencia.inconsistente;
      alerts.inconsistent(print, store.now());
    }
    evidence.aplicar(status, size, receivedAt);
    return status;
  }

  public enum CheckResult {
    RECEIVED,
    RECEIVED_LATE,
    NOT_RECEIVED,
    INCONSISTENT,
    OUTSIDE_WINDOW,
    INCONCLUSIVE,
    OBSOLETE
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
