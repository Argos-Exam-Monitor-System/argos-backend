package br.edu.argos.presets.api;

import java.util.Objects;
import java.util.UUID;

/**
 * Item da blacklist de uma sessão, no formato de {@code blacklist.items} da SPEC-006, seção 7.8
 * (SPEC-011, seção 7.6).
 *
 * @param id id do item do catálogo, ou do item do preset quando o item é livre
 * @param category {@code program}, {@code site}, {@code extension} ou {@code general_signal}
 * @param source {@code catalog} ou {@code free}
 * @param rulesJson características de reconhecimento, em JSON, no formato de {@code rules}
 */
public record BlacklistEntry(
    UUID id, String name, String category, String source, String rulesJson) {

  public static final String SOURCE_CATALOG = "catalog";
  public static final String SOURCE_FREE = "free";
  public static final String CATEGORY_GENERAL_SIGNAL = "general_signal";

  public BlacklistEntry {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(category, "category");
    Objects.requireNonNull(source, "source");
    Objects.requireNonNull(rulesJson, "rulesJson");
  }

  /** O item como objeto JSON, com {@code rules} copiado sem conversão. */
  public String toJson() {
    return "{\"id\":"
        + JsonText.quote(id.toString())
        + ",\"name\":"
        + JsonText.quote(name)
        + ",\"category\":"
        + JsonText.quote(category)
        + ",\"source\":"
        + JsonText.quote(source)
        + ",\"rules\":"
        + rulesJson
        + "}";
  }
}
