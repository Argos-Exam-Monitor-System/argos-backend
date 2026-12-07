package br.edu.argos.reports.messaging;

import br.edu.argos.reports.api.RelatorioSolicitado;
import br.edu.argos.reports.domain.PdfFile;
import br.edu.argos.reports.domain.ReportCompletion;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Mensagens de {@code api.relatorios.gerar} e {@code api.relatorios.concluidos} ({@code
 * docs/contracts/messaging.md}; SPEC-022, seções 7.6 e 7.7): JSON em snake_case, ids UUID e datas
 * ISO-8601 em UTC.
 */
final class ReportMessages {

  /** Header AMQP com o recibo da reserva de geração (P-02). */
  static final String RECEIPT_HEADER = "receipt";

  private static final JsonMapper JSON =
      JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

  private ReportMessages() {}

  static byte[] write(RelatorioSolicitado request) {
    return JSON.writeValueAsBytes(
        new RequestMessage(
            request.reportId(),
            request.sessionId(),
            request.participationId(),
            request.type().name(),
            request.requestedBy(),
            request.requestedAt().toString()));
  }

  /**
   * Lê a conclusão.
   *
   * @param receipt valor do header {@code receipt}, ou {@code null}
   * @throws UnreadableMessageException JSON inválido, campo obrigatório ausente ou valor fora do
   *     contrato
   */
  static ReportCompletion read(byte[] body, Object receipt) {
    try {
      var message = JSON.readValue(body, CompletionMessage.class);
      var outcome =
          switch (message.status()) {
            case "processing" -> ReportCompletion.Outcome.PROCESSING;
            case "ready" -> ReportCompletion.Outcome.READY;
            case "failed" -> ReportCompletion.Outcome.FAILED;
            default -> throw new IllegalArgumentException("Status inválido.");
          };
      var pdf =
          outcome == ReportCompletion.Outcome.READY
              ? new PdfFile(message.storageKey(), message.sha256(), message.pages())
              : null;
      return new ReportCompletion(
          message.reportId(),
          outcome,
          pdf,
          outcome == ReportCompletion.Outcome.FAILED ? message.error() : null,
          receipt == null ? null : UUID.fromString(receipt.toString()));
    } catch (RuntimeException unreadable) {
      // Sem a causa: a mensagem do parser pode citar trechos do conteúdo.
      throw new UnreadableMessageException();
    }
  }

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record RequestMessage(
      @JsonProperty("report_id") UUID reportId,
      @JsonProperty("session_id") UUID sessionId,
      @JsonProperty("participation_id") UUID participationId,
      String type,
      @JsonProperty("requested_by") UUID requestedBy,
      @JsonProperty("requested_at") String requestedAt) {}

  record CompletionMessage(
      @JsonProperty(value = "report_id", required = true) UUID reportId,
      @JsonProperty(required = true) String status,
      @JsonProperty("storage_key") String storageKey,
      String sha256,
      Integer pages,
      String error) {}

  /** A mensagem não tem como ser processada: vai direto para a DLQ (SPEC-022, seção 7.7). */
  static final class UnreadableMessageException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    UnreadableMessageException() {
      super("Mensagem ilegível.");
    }
  }
}
