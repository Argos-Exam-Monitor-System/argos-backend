package br.edu.argos.reports.domain.exceptions;

/** Token sem os dados para registrar o solicitante em {@code Usuarios}: {@code 403}. */
public final class UnregisteredUserException extends ReportException {

  public UnregisteredUserException() {
    super("Não foi possível identificar o usuário autenticado.");
  }
}
