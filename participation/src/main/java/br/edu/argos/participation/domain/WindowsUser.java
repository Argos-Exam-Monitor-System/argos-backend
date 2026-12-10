package br.edu.argos.participation.domain;

import java.util.Locale;

/**
 * Comparação do usuário do Windows com a matrícula do SUAP (RF-05, RN-05A; SPEC-013, Q-05). A conta
 * do Windows é só informação auxiliar: a divergência vira alerta, não impede o pedido.
 */
public final class WindowsUser {

  private WindowsUser() {}

  /**
   * Sem espaços nas pontas, sem o prefixo de domínio ({@code LAB\20231234}) e sem o sufixo de UPN
   * ({@code 20231234@lab.local}), em minúsculas.
   */
  public static String normalize(String windowsUser) {
    var value = windowsUser.strip();
    var domain = value.lastIndexOf('\\');
    if (domain >= 0) {
      value = value.substring(domain + 1);
    }
    var upn = value.indexOf('@');
    if (upn >= 0) {
      value = value.substring(0, upn);
    }
    return value.strip().toLowerCase(Locale.ROOT);
  }

  /** Divergente quando a matrícula falta ou não é igual ao usuário normalizado. */
  public static boolean differsFrom(String windowsUser, String registration) {
    if (registration == null || registration.isBlank()) {
      return true;
    }
    return !normalize(windowsUser).equals(registration.strip().toLowerCase(Locale.ROOT));
  }
}
