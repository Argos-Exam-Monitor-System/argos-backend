package br.edu.argos.monitoring.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Identidade do evento original, da conexão e da sessão para o módulo evidence. */
public interface EvidenceEventDirectory {

  List<PrintRegistrado> findPrints(UUID evidenceId);

  Optional<Scope> findConnection(UUID connectionId);

  boolean hasParticipation(UUID sessionId, UUID participationId);

  Optional<UUID> findTeacher(UUID eventId);

  /** Consulta o encerramento efetivo e mantém a sessão estável até o commit do recebimento. */
  Optional<Instant> lockSessionEnd(UUID sessionId);

  record Scope(UUID sessionId, UUID participationId, UUID connectionId) {}
}
