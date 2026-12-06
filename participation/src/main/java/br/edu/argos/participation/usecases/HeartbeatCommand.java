package br.edu.argos.participation.usecases;

/**
 * Pedido do heartbeat (SPEC-006, seção 7.8; SPEC-014, seção 7.2).
 *
 * @param lastSequence última sequência gerada pelo cliente nesta conexão
 * @param blacklistVersion versão que o cliente tem; 0 quando não tem nenhuma
 * @param hasCredentials o cliente já tem o token da prova e a chave HMAC em memória
 */
public record HeartbeatCommand(long lastSequence, int blacklistVersion, boolean hasCredentials) {

  public HeartbeatCommand {
    if (lastSequence < 0 || blacklistVersion < 0) {
      throw new IllegalArgumentException("Sequência e versão não podem ser negativas.");
    }
  }
}
