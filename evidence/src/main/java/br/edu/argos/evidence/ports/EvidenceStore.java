package br.edu.argos.evidence.ports;

import br.edu.argos.evidence.domain.EvidenceReceipt;
import br.edu.argos.evidence.persistence.entities.Evidencia;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EvidenceStore {

  void lock(UUID evidenceId);

  Instant now();

  Optional<Evidencia> find(UUID evidenceId);

  boolean hasEvidenceForEvent(UUID eventId);

  void insert(Evidencia evidence);

  Optional<StoredReceipt> findReceipt(UUID evidenceId);

  void insertReceipt(EvidenceReceipt receipt);

  void recordOrigin(UUID evidenceId, UUID connectionId);

  void reconcileReceipt(UUID evidenceId);

  void rejectReceipt(UUID evidenceId, String reason);

  void markOriginUnverified(UUID evidenceId);

  void recordMissingEventAlert(UUID evidenceId, UUID alertId);

  List<UUID> dueReceipts();

  List<PendingCheck> dueChecks(Instant now, PendingCheck after, int limit);

  /** Com a linha da sessão já travada, confere se o encerramento automático ainda não venceu. */
  boolean beforeSessionDeadline(UUID sessionId);

  boolean hasOnlyConnection(UUID participationId, UUID connectionId);

  record PendingCheck(UUID id, String storageKey, Instant endedAt) {}

  record StoredReceipt(
      EvidenceReceipt receipt, Instant firstSeenAt, boolean resolved, UUID missingEventAlert) {}
}
