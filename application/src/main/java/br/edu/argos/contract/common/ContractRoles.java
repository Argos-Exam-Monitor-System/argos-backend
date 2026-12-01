package br.edu.argos.contract.common;

/**
 * Papéis aceitos por operação, publicados na extensão {@value #EXTENSION} (SPEC-006, seção 7.4). Os
 * valores são arrays JSON lidos com {@code parseValue = true}. A validação dos papéis é da T07.
 */
public final class ContractRoles {

  public static final String EXTENSION = "x-argos-roles";
  public static final String PARTICIPANT = "[\"participante\"]";
  public static final String DASHBOARD = "[\"professor\",\"coordenador\"]";
  public static final String COORDINATOR = "[\"coordenador\"]";

  public static final String BEARER_SCHEME = "bearer-jwt";
  public static final String API_KEY_SCHEME = "api-key";

  private ContractRoles() {}
}
