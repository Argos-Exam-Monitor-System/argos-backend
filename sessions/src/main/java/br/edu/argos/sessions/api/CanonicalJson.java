package br.edu.argos.sessions.api;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * JSON canônico conforme a RFC 8785 (JCS), usado no campo {@code data} do HMAC encadeado (decisão
 * {@code T16}; SPEC-012, P-07) e no conteúdo assinado da blacklist (API-Q-07). Fica em {@code
 * sessions :: api} para que a assinatura da blacklist e o módulo {@code monitoring} usem a mesma
 * implementação sem ciclo entre módulos (SPEC-014, P-02).
 *
 * <p>Aceita a árvore que o Jackson produz para {@code data}: {@link Map} com chaves {@link String},
 * {@link List}, {@link String}, {@link Number}, {@link Boolean} e {@code null}. Os números são
 * tratados como IEEE 754 de precisão dupla e escritos pela regra do ECMAScript; chaves de objeto
 * são ordenadas pelas unidades UTF-16, que é a ordem de {@link String#compareTo}.
 */
public final class CanonicalJson {

  private static final char[] HEX = "0123456789abcdef".toCharArray();

  private CanonicalJson() {}

  /**
   * Serializa o valor em JSON canônico.
   *
   * @throws IllegalArgumentException se houver tipo fora do JSON, chave não textual, número não
   *     finito ou texto com surrogate sem par
   */
  public static String serialize(Object value) {
    var out = new StringBuilder();
    write(out, value);
    return out.toString();
  }

  private static void write(StringBuilder out, Object value) {
    if (value == null) {
      out.append("null");
    } else if (value instanceof String text) {
      writeString(out, text);
    } else if (value instanceof Boolean bool) {
      out.append(bool.booleanValue());
    } else if (value instanceof Number number) {
      out.append(EcmaScriptNumber.format(toDouble(number)));
    } else if (value instanceof Map<?, ?> map) {
      writeObject(out, map);
    } else if (value instanceof List<?> list) {
      writeArray(out, list);
    } else {
      throw new IllegalArgumentException(
          "Tipo sem representação em JSON: " + value.getClass().getName());
    }
  }

  private static void writeObject(StringBuilder out, Map<?, ?> map) {
    var sorted = new TreeMap<String, Object>();
    for (var entry : map.entrySet()) {
      if (!(entry.getKey() instanceof String key)) {
        throw new IllegalArgumentException("Chave de objeto JSON precisa ser texto.");
      }
      sorted.put(key, entry.getValue());
    }
    out.append('{');
    var first = true;
    for (var entry : sorted.entrySet()) {
      if (!first) {
        out.append(',');
      }
      first = false;
      writeString(out, entry.getKey());
      out.append(':');
      write(out, entry.getValue());
    }
    out.append('}');
  }

  private static void writeArray(StringBuilder out, List<?> list) {
    out.append('[');
    for (var index = 0; index < list.size(); index++) {
      if (index > 0) {
        out.append(',');
      }
      write(out, list.get(index));
    }
    out.append(']');
  }

  /** Escape mínimo da RFC 8785, seção 3.2.2.2; o resto vai literal. */
  private static void writeString(StringBuilder out, String text) {
    out.append('"');
    for (var index = 0; index < text.length(); index++) {
      var character = text.charAt(index);
      switch (character) {
        case '"' -> out.append("\\\"");
        case '\\' -> out.append("\\\\");
        case '\b' -> out.append("\\b");
        case '\f' -> out.append("\\f");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        default -> {
          if (character < 0x20) {
            out.append("\\u00").append(HEX[character >> 4]).append(HEX[character & 0xf]);
          } else if (Character.isHighSurrogate(character)) {
            if (index + 1 >= text.length() || !Character.isLowSurrogate(text.charAt(index + 1))) {
              throw new IllegalArgumentException("Texto com surrogate UTF-16 sem par.");
            }
            out.append(character).append(text.charAt(++index));
          } else if (Character.isLowSurrogate(character)) {
            throw new IllegalArgumentException("Texto com surrogate UTF-16 sem par.");
          } else {
            out.append(character);
          }
        }
      }
    }
    out.append('"');
  }

  /** Todo número JSON é um IEEE 754 de precisão dupla (RFC 8785, seção 3.2.2.3). */
  private static double toDouble(Number number) {
    var value = number.doubleValue();
    if (!Double.isFinite(value)) {
      throw new IllegalArgumentException("Número sem representação em JSON (NaN ou infinito).");
    }
    return value;
  }
}
