package br.edu.argos.sessions.ports;

import br.edu.argos.sessions.domain.Session;
import java.util.List;

/** Página de sessões, no formato da lista paginada da SPEC-006. */
public record SessionPage(
    List<Session> items, int page, int size, long totalItems, int totalPages) {

  public SessionPage {
    items = List.copyOf(items);
  }
}
