package br.edu.argos.participation.http.controllers;

/**
 * Valores de documentação iguais aos de {@code br.edu.argos.contract.common.ContractRoles}
 * (SPEC-006, seção 7.4): papéis por operação e esquema de segurança.
 */
final class ContractDocs {

  static final String ROLES_EXTENSION = "x-argos-roles";
  static final String DASHBOARD = "[\"professor\",\"coordenador\"]";
  static final String PARTICIPANT = "[\"participante\"]";
  static final String BEARER_SCHEME = "bearer-jwt";

  private ContractDocs() {}
}
