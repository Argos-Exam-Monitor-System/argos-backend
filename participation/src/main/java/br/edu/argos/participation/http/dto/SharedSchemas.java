package br.edu.argos.participation.http.dto;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * Tipos do contrato v1 que as rotas da participação compartilham com áreas que ainda estão no
 * pacote de exemplo da T05 (SPEC-006, seção 7.2), como a conexão (T15) e o SSE (T21). Os nomes e as
 * anotações são iguais aos de {@code br.edu.argos.contract.common}, então o schema publicado é o
 * mesmo. Uma mudança em um precisa ser repetida no outro até a área restante sair do exemplo.
 */
public final class SharedSchemas {

  private SharedSchemas() {}

  @Schema(description = "Participante identificado pelo SUAP (RF-04).")
  public record ParticipantRef(
      @Schema(
              description = "Id do usuário participante.",
              example = Examples.PARTICIPANT_ID,
              requiredMode = REQUIRED)
          UUID id,
      @Schema(description = "Matrícula.", example = Examples.REGISTRATION, requiredMode = REQUIRED)
          String registration,
      @Schema(description = "Nome.", example = Examples.PARTICIPANT_NAME, requiredMode = REQUIRED)
          String name) {}

  /** DER: tipo_status_participacao. */
  @Schema(enumAsRef = true, description = "Estado da participação.")
  public enum ParticipationStatus {
    pending,
    approved,
    rejected,
    ended
  }

  /** DER: tipo_status_conexao. */
  @Schema(enumAsRef = true, description = "Estado da conexão de um computador.")
  public enum ConnectionStatus {
    online,
    offline,
    closed
  }
}
