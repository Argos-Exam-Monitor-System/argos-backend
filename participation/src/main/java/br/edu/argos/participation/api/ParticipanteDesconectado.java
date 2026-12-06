package br.edu.argos.participation.api;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A conexão de um participante aprovado ficou mais de 15 s sem heartbeat com a sessão em andamento
 * (RNF-31, RF-34; SPEC-014, seção 7.6). Publicado uma vez por desconexão, na transação que passa a
 * conexão a {@code offline}. O módulo {@code monitoring} grava o alerta do servidor {@code
 * participant_disconnected} (PT-PD-01); o SSE é da T21. Não é conclusão de irregularidade (RN-10).
 *
 * @param participantId {@code Usuarios.id} do participante
 * @param lastSeenAt último heartbeat recebido (ou o pedido de ingresso, se não houve nenhum)
 * @param disconnectedAt instante em que o limite de 15 s foi passado
 */
public record ParticipanteDesconectado(
    UUID participationId,
    UUID sessionId,
    UUID participantId,
    UUID connectionId,
    Instant lastSeenAt,
    Instant disconnectedAt) {

  public ParticipanteDesconectado {
    Objects.requireNonNull(participationId, "participationId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(connectionId, "connectionId");
    Objects.requireNonNull(lastSeenAt, "lastSeenAt");
    Objects.requireNonNull(disconnectedAt, "disconnectedAt");
  }
}
