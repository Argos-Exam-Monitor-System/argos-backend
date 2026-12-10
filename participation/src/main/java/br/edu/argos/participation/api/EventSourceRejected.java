package br.edu.argos.participation.api;

import java.util.Objects;

/** Envio de eventos recusado pela participação (SPEC-015, seção 7.2, Q-01). */
public final class EventSourceRejected extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Motivo, que a rota traduz em status HTTP. */
  public enum Reason {
    /** Conexão, participação ou sessão inexistente: 404. */
    NOT_FOUND("Conexão inexistente."),
    /**
     * Conexão de outro participante, participação que não foi aprovada ou conexão que aguarda a
     * autorização da troca de computador (SPEC-028, Q-05): 403.
     */
    FORBIDDEN(
        "A conexão é de outro participante, a participação não foi aprovada ou a troca de"
            + " computador ainda não foi autorizada."),
    /** Conexão encerrada e substituída por outra da mesma participação: 409. */
    REPLACED(
        "A conexão foi substituída por outra do mesmo participante; use a conexão mais recente."),
    /** Sessão ainda não iniciada: não há monitoramento (RN-06): 409. */
    NOT_STARTED("A sessão ainda não começou; não há monitoramento antes do início.");

    private final String message;

    Reason(String message) {
      this.message = message;
    }
  }

  private final Reason reason;

  public EventSourceRejected(Reason reason) {
    super(Objects.requireNonNull(reason, "reason").message);
    this.reason = reason;
  }

  public Reason reason() {
    return reason;
  }
}
