package br.edu.argos.monitoring.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Uma versão da blacklist da sessão, lida para a reaplicação no consumo (RF-39; SPEC-015, seção
 * 7.10). As regras são as de {@code rules} (SPEC-006, seção 7.8; V3 da T12), comparadas com os
 * campos de {@code data} combinados na P-03:
 *
 * <ul>
 *   <li>{@code process_started} e {@code process_ended}: {@code name} com {@code process_names} e
 *       {@code original_name} com {@code original_names}, sem diferenciar maiúsculas; {@code
 *       signer} com {@code signers}, igual; {@code command_line} com {@code command_line_contains},
 *       por trecho e sem diferenciar maiúsculas;
 *   <li>{@code browser_url_changed}: o host de {@code url} igual a um de {@code domains} ou
 *       subdomínio dele, ou {@code url} contendo um de {@code urls}, sem diferenciar maiúsculas;
 *       termo vazio não bate com nada e o domínio é comparado sem o ponto final (argos-client,
 *       SPEC-009, D-03);
 *   <li>{@code browser_extension_detected} e {@code vscode_extension_detected}: {@code
 *       extension_id} com {@code extension_ids}, sem diferenciar maiúsculas.
 * </ul>
 *
 * <p>O título da janela é registro e não é reaplicado (PT-PD-03). Os demais {@code type} sem regra
 * são registro para a API, salvo os sinais gerais, sempre alerta (RN-19).
 */
public final class Blacklist {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final List<Item> items;

  private Blacklist(List<Item> items) {
    this.items = List.copyOf(items);
  }

  /**
   * Lê os itens no formato entregue ao cliente.
   *
   * @throws IllegalArgumentException se o JSON não for uma lista de itens
   */
  public static Blacklist parse(String itemsJson) {
    JsonNode root;
    try {
      root = JSON.readTree(itemsJson);
    } catch (JacksonException exception) {
      throw new IllegalArgumentException("Itens da blacklist ilegíveis.", exception);
    }
    if (root == null || !root.isArray()) {
      throw new IllegalArgumentException("Os itens da blacklist não são uma lista.");
    }
    var items = new ArrayList<Item>();
    for (var node : root) {
      var rules = node.path("rules");
      items.add(
          new Item(
              uuid(node.path("id").asString(null)),
              node.path("name").asString(""),
              strings(rules, "process_names"),
              strings(rules, "original_names"),
              strings(rules, "signers"),
              strings(rules, "command_line_contains"),
              strings(rules, "domains"),
              strings(rules, "urls"),
              strings(rules, "extension_ids")));
    }
    return new Blacklist(items);
  }

  /** Classificação da API para o evento (seção 7.10, Q-08). */
  public ServerClassification classify(String type, Map<String, ?> data) {
    var generalSignal = ClientEventTypes.generalSignalItem(type);
    if (generalSignal.isPresent()) {
      return new ServerClassification(
          EventClassification.ALERT, nameOf(generalSignal.get()).orElse(null));
    }
    return match(type, data)
        .map(name -> new ServerClassification(EventClassification.ALERT, name))
        .orElse(new ServerClassification(EventClassification.RECORD, null));
  }

  /** Nome do item da versão, se ela tiver esse item. */
  public Optional<String> nameOf(UUID itemId) {
    return items.stream().filter(item -> itemId.equals(item.id())).map(Item::name).findFirst();
  }

  /** Nome do primeiro item cujas regras batem com {@code data}. */
  public Optional<String> match(String type, Map<String, ?> data) {
    return items.stream().filter(item -> item.matches(type, data)).map(Item::name).findFirst();
  }

  /** Classificação da API e o item que ela encontrou, se encontrou. */
  public record ServerClassification(EventClassification classification, String itemName) {}

  private record Item(
      UUID id,
      String name,
      List<String> processNames,
      List<String> originalNames,
      List<String> signers,
      List<String> commandLineContains,
      List<String> domains,
      List<String> urls,
      List<String> extensionIds) {

    boolean matches(String type, Map<String, ?> data) {
      return switch (type) {
        case ClientEventTypes.PROCESS_STARTED, ClientEventTypes.PROCESS_ENDED ->
            matchesProcess(data);
        case ClientEventTypes.BROWSER_URL_CHANGED -> matchesUrl(text(data, "url"));
        case ClientEventTypes.BROWSER_EXTENSION_DETECTED,
            ClientEventTypes.VSCODE_EXTENSION_DETECTED ->
            anyEqualsIgnoreCase(extensionIds, text(data, "extension_id"));
        default -> false;
      };
    }

    private boolean matchesProcess(Map<String, ?> data) {
      var commandLine = text(data, "command_line");
      return anyEqualsIgnoreCase(processNames, text(data, "name"))
          || anyEqualsIgnoreCase(originalNames, text(data, "original_name"))
          || (text(data, "signer") != null && signers.contains(text(data, "signer")))
          || (commandLine != null
              && commandLineContains.stream()
                  .anyMatch(fragment -> lower(commandLine).contains(lower(fragment))));
    }

    private boolean matchesUrl(String url) {
      if (url == null) {
        return false;
      }
      var host = host(url);
      return (host != null
              && domains.stream()
                  .map(domain -> withoutFinalDot(lower(domain)))
                  .anyMatch(
                      domain ->
                          !domain.isEmpty()
                              && (host.equals(domain) || host.endsWith("." + domain))))
          || urls.stream().anyMatch(term -> !term.isEmpty() && lower(url).contains(lower(term)));
    }
  }

  private static boolean anyEqualsIgnoreCase(List<String> values, String candidate) {
    return candidate != null && values.stream().anyMatch(candidate::equalsIgnoreCase);
  }

  private static String text(Map<String, ?> data, String field) {
    return data != null && data.get(field) instanceof String text && !text.isEmpty() ? text : null;
  }

  private static String host(String url) {
    try {
      var host = new URI(url.strip()).getHost();
      return host == null ? null : withoutFinalDot(lower(host));
    } catch (URISyntaxException exception) {
      return null;
    }
  }

  /**
   * {@code chatgpt.com.} é o mesmo site que {@code chatgpt.com}; tira um ponto só, como o cliente.
   */
  private static String withoutFinalDot(String host) {
    return host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
  }

  private static String lower(String text) {
    return text.toLowerCase(Locale.ROOT);
  }

  private static List<String> strings(JsonNode rules, String field) {
    var values = new ArrayList<String>();
    rules.path(field).forEach(value -> values.add(value.asString("")));
    return values;
  }

  private static UUID uuid(String text) {
    try {
      return text == null ? null : UUID.fromString(text);
    } catch (IllegalArgumentException exception) {
      return null;
    }
  }
}
