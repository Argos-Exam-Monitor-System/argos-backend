package br.edu.argos.sessions.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Busca da sessão pelo código de ingresso, para o ingresso da T14 (SPEC-011, seção 7.1). O código é
 * aceito até o encerramento da sessão (RF-12).
 */
public interface SessionAccessCodes {

  /**
   * Id da sessão não finalizada com o código informado, depois de normalizado (maiúsculas, sem
   * espaços). Vazio para código inexistente, substituído ou de sessão finalizada; a T14 responde os
   * dois casos com a mesma mensagem (API-Q-05).
   */
  Optional<UUID> findOpenSessionByCode(String code);
}
