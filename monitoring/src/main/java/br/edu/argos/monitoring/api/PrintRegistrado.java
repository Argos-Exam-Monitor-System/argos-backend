package br.edu.argos.monitoring.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Um evento do cliente com print foi gravado (RF-36; SPEC-015, seção 7.12, Q-09). O arquivo vai
 * para o Serviço de Evidências; a T23 cria a evidência pendente com o hash declarado e a compara
 * com o aviso de {@code api.evidencias.recebidas}. Repetição descartada não publica.
 *
 * @param evidenceSha256 SHA-256 declarado do JPEG, em hexadecimal minúsculo (RNF-22)
 */
public record PrintRegistrado(
    UUID eventId,
    UUID sessionId,
    UUID participationId,
    UUID connectionId,
    UUID evidenceId,
    String evidenceSha256,
    Instant occurredAt) {

  public PrintRegistrado {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(evidenceId, "evidenceId");
    Objects.requireNonNull(evidenceSha256, "evidenceSha256");
    Objects.requireNonNull(occurredAt, "occurredAt");
  }
}
