package br.edu.argos.sessions.usecases;

import br.edu.argos.sessions.api.CanonicalJson;
import br.edu.argos.sessions.domain.BlacklistVersion;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * Forma canônica (RFC 8785) do {@code conteudo} de uma versão, o objeto {@code {version, items}}
 * que a API assina (API-Q-07; SPEC-014, seção 7.4).
 */
final class BlacklistCanonicalForm {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final int version;
  private final List<?> items;

  private BlacklistCanonicalForm(int version, List<?> items) {
    this.version = version;
    this.items = items;
  }

  static BlacklistCanonicalForm of(BlacklistVersion blacklist) {
    var content = JSON.readValue(blacklist.content(), Map.class);
    if (!(content.get("version") instanceof Number version)
        || version.intValue() != blacklist.version()) {
      throw new IllegalStateException("O conteúdo da versão não traz a própria versão.");
    }
    if (!(content.get("items") instanceof List<?> items) || content.size() != 2) {
      throw new IllegalStateException("O conteúdo da versão não é {version, items}.");
    }
    return new BlacklistCanonicalForm(blacklist.version(), items);
  }

  /** Bytes assinados: UTF-8 do JSON canônico de {@code {version, items}}. */
  byte[] signedBytes() {
    var content = new LinkedHashMap<String, Object>();
    content.put("version", version);
    content.put("items", items);
    return CanonicalJson.serialize(content).getBytes(StandardCharsets.UTF_8);
  }

  /** Os itens em JSON canônico, como vão na resposta do heartbeat. */
  String itemsJson() {
    return CanonicalJson.serialize(items);
  }
}
