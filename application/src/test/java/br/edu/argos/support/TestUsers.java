package br.edu.argos.support;

import br.edu.argos.contract.common.ExampleValues;

/**
 * Usuários sintéticos dos testes (SPEC-007, seção 9.2). O professor A é o professor das sessões de
 * exemplo da T05. As matrículas seguem o padrão fictício do realm.
 */
public final class TestUsers {

  public static final String PROFESSOR_A = ExampleValues.TEACHER_ID;
  public static final String PROFESSOR_B = "0b9c8d7e-6f5a-4b3c-8d2e-1f0a9b8c7d6e";
  public static final String COORDINATOR = "c0c1c2c3-d4d5-4e6f-8a7b-9c8d7e6f5a4b";
  public static final String PARTICIPANT = "a1a2a3a4-b5b6-4c7d-8e9f-0a1b2c3d4e5f";
  public static final String NO_ROLE = "f0e1d2c3-b4a5-4968-8776-5a4b3c2d1e0f";

  public static final String PROFESSOR_A_REGISTRATION = "90000001";
  public static final String PROFESSOR_B_REGISTRATION = "90000002";
  public static final String COORDINATOR_REGISTRATION = "90000003";
  public static final String PARTICIPANT_REGISTRATION = "90000004";

  private TestUsers() {}
}
