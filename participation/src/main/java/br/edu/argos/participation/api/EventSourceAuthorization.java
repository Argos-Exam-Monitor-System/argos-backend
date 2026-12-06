package br.edu.argos.participation.api;

import java.util.UUID;

/**
 * Autorização do envio de eventos pela conexão (SPEC-015, seção 7.2, P-05): o usuário atual é o
 * participante dono da conexão, a participação foi aprovada (confirmada, ou encerrada depois de
 * aprovada), a conexão não foi substituída e a sessão já começou.
 */
public interface EventSourceAuthorization {

  /**
   * @throws EventSourceRejected quando a conexão não existe, é de outro participante, a
   *     participação não foi aprovada, a conexão foi substituída ou a sessão não começou
   */
  EventSource authorize(UUID connectionId);
}
