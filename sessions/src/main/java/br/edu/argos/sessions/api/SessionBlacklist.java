package br.edu.argos.sessions.api;

import java.util.Objects;

/**
 * Uma versão da blacklist da sessão, para a reaplicação no consumo dos eventos (RF-39; SPEC-015,
 * seção 7.10). As versões são imutáveis (PT-PD-08), então quem lê pode guardar em cache.
 *
 * @param itemsJson os itens em JSON canônico, no formato entregue ao cliente no heartbeat
 */
public record SessionBlacklist(int version, String itemsJson) {

  public SessionBlacklist {
    Objects.requireNonNull(itemsJson, "itemsJson");
  }
}
