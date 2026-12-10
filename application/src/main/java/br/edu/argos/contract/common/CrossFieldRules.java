package br.edu.argos.contract.common;

import java.util.Map;

/**
 * Regras entre campos do mesmo corpo, verificadas por {@link CrossFieldValid} (SPEC-007, seção
 * 7.8). O erro é reportado no campo a corrigir, e não em um nome de método.
 */
public interface CrossFieldRules {

  /**
   * Regras violadas: nome do componente Java a corrigir (vazio para o próprio objeto) e mensagem em
   * português. Vazio quando o corpo é coerente.
   */
  Map<String, String> crossFieldViolations();
}
