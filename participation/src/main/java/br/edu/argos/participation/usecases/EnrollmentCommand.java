package br.edu.argos.participation.usecases;

import br.edu.argos.participation.domain.EnvironmentReport;
import java.time.Instant;
import java.util.Objects;

/**
 * Pedido de ingresso (RF-18, RF-19). O participante vem do token, nunca do corpo (RF-04).
 *
 * @param code código digitado; nunca registrado em log
 * @param computerIdHash hash do identificador do computador (RF-06)
 */
public record EnrollmentCommand(
    String code,
    Instant noticeAcceptedAt,
    String computerIdHash,
    String hostname,
    EnvironmentReport environment) {

  public EnrollmentCommand {
    Objects.requireNonNull(code, "code");
    Objects.requireNonNull(noticeAcceptedAt, "noticeAcceptedAt");
    Objects.requireNonNull(computerIdHash, "computerIdHash");
    Objects.requireNonNull(hostname, "hostname");
    Objects.requireNonNull(environment, "environment");
  }

  /** Sem o código, para que ele não apareça em log nem em mensagem de erro. */
  @Override
  public String toString() {
    return "EnrollmentCommand[computerIdHash=" + computerIdHash + ", hostname=" + hostname + "]";
  }
}
