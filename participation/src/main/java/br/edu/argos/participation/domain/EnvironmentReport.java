package br.edu.argos.participation.domain;

import java.util.Objects;

/**
 * Dados do computador enviados no pedido de ingresso (RF-05, RF-19).
 *
 * @param initialState situação inicial do ambiente em JSON (RF-19)
 */
public record EnvironmentReport(String os, String windowsUser, String initialState) {

  public EnvironmentReport {
    Objects.requireNonNull(os, "os");
    Objects.requireNonNull(windowsUser, "windowsUser");
    Objects.requireNonNull(initialState, "initialState");
  }
}
