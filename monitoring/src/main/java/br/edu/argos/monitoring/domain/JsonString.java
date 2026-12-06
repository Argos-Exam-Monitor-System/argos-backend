package br.edu.argos.monitoring.domain;

/** Texto como string JSON, com o escape da RFC 8259. */
final class JsonString {

  private JsonString() {}

  static String quote(String text) {
    var out = new StringBuilder(text.length() + 2).append('"');
    for (var index = 0; index < text.length(); index++) {
      var character = text.charAt(index);
      switch (character) {
        case '"' -> out.append("\\\"");
        case '\\' -> out.append("\\\\");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        case '\b' -> out.append("\\b");
        case '\f' -> out.append("\\f");
        default -> {
          if (character < 0x20) {
            out.append(String.format("\\u%04x", (int) character));
          } else {
            out.append(character);
          }
        }
      }
    }
    return out.append('"').toString();
  }
}
