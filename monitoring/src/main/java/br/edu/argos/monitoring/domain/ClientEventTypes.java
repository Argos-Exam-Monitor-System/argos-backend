package br.edu.argos.monitoring.domain;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Catálogo de {@code type} dos eventos do cliente, versão de 03/12 do contrato de eventos e
 * integridade do argos-infra (API-Q-10; SPEC-015, seção 7.6). {@code type} novo entra por PR no
 * contrato e nesta constante. Os {@code type} gerados pela API não são aceitos do cliente.
 */
public final class ClientEventTypes {

  public static final String PROCESS_STARTED = "process_started";
  public static final String PROCESS_ENDED = "process_ended";
  public static final String BROWSER_URL_CHANGED = "browser_url_changed";
  public static final String BROWSER_EXTENSION_DETECTED = "browser_extension_detected";
  public static final String VSCODE_EXTENSION_DETECTED = "vscode_extension_detected";

  /** Os 20 {@code type} da tabela "Eventos do cliente" do contrato. */
  public static final Set<String> ALL =
      Set.of(
          "monitoring_started",
          "monitoring_stopped",
          PROCESS_STARTED,
          PROCESS_ENDED,
          "window_focus_changed",
          "window_hidden_from_capture",
          BROWSER_URL_CHANGED,
          "browser_ai_sidebar_opened",
          BROWSER_EXTENSION_DETECTED,
          VSCODE_EXTENSION_DETECTED,
          "monitor_connected",
          "removable_storage_connected",
          "network_changed",
          "proxy_changed",
          "virtual_machine_detected",
          "debugger_attached",
          "clock_changed",
          "windows_session_locked",
          "windows_session_switched",
          "client_tampering_detected");

  /**
   * {@code type} de sinal geral (RN-19), sempre alerta, e o item de sinal geral do catálogo que
   * corresponde a cada um (V3 da T12, ids fixos 4xx; SPEC-015, Q-08). Acesso remoto, máquina
   * virtual por processo e navegador não suportado chegam como {@code process_started} e batem com
   * as regras dos itens 402, 403 e 414.
   */
  private static final Map<String, UUID> GENERAL_SIGNALS =
      Map.of(
          "window_hidden_from_capture", catalogItem(401),
          "virtual_machine_detected", catalogItem(403),
          "network_changed", catalogItem(404),
          "proxy_changed", catalogItem(405),
          "monitor_connected", catalogItem(406),
          "client_tampering_detected", catalogItem(408),
          "clock_changed", catalogItem(409),
          "windows_session_locked", catalogItem(410),
          "windows_session_switched", catalogItem(410),
          "debugger_attached", catalogItem(411));

  private ClientEventTypes() {}

  public static boolean isClientType(String type) {
    return type != null && ALL.contains(type);
  }

  public static boolean isGeneralSignal(String type) {
    return GENERAL_SIGNALS.containsKey(type);
  }

  /** Item de sinal geral do catálogo para o {@code type}, se for sinal geral. */
  public static Optional<UUID> generalSignalItem(String type) {
    return Optional.ofNullable(GENERAL_SIGNALS.get(type));
  }

  private static UUID catalogItem(int number) {
    return UUID.fromString("ca7a1060-0000-4000-8000-%012d".formatted(number));
  }
}
