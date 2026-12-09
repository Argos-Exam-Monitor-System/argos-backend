package br.edu.argos.monitoring.api;

import br.edu.argos.monitoring.api.EvidenceEventDirectory.Scope;
import java.time.Instant;
import java.util.UUID;

/** Alertas de integridade da T23, registrados na mesma transação do recibo. */
public interface EvidenceAlerts {

  UUID inconsistent(PrintRegistrado print, Instant detectedAt);

  UUID eventMissing(Scope origin, UUID evidenceId, Instant detectedAt);
}
