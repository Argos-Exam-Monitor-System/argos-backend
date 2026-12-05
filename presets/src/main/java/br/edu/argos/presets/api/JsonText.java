package br.edu.argos.presets.api;

/** Texto JSON escapado (RFC 8259), para montar a blacklist sem depender de uma biblioteca. */
public final class JsonText {

  private JsonText() {}

  /** O texto entre aspas, com aspas, barra invertida e caracteres de controle escapados. */
  public static String quote(String text) {
    var json = new StringBuilder(text.length() + 2).append('"');
    for (var index = 0; index < text.length(); index++) {
      var character = text.charAt(index);
      switch (character) {
        case '"' -> json.append("\\\"");
        case '\\' -> json.append("\\\\");
        case '\n' -> json.append("\\n");
        case '\r' -> json.append("\\r");
        case '\t' -> json.append("\\t");
        case '\b' -> json.append("\\b");
        case '\f' -> json.append("\\f");
        default -> {
          if (character < 0x20) {
            json.append(String.format("\\u%04x", (int) character));
          } else {
            json.append(character);
          }
        }
      }
    }
    return json.append('"').toString();
  }
}
