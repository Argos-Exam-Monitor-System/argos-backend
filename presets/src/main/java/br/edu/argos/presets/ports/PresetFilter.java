package br.edu.argos.presets.ports;

import java.util.UUID;

/**
 * Filtros da lista de presets (SPEC-030, P-02). Cada campo nulo não filtra; os presentes se somam.
 *
 * @param nameContains trecho do nome, sem diferenciar maiúsculas; vazio vale como ausente
 * @param author autoria em relação ao usuário {@code viewerId}
 * @param viewerId {@code Usuarios.id} de quem consulta; {@code null} quando ainda não registrado
 * @param catalogItemId presets com ao menos um item deste item do catálogo
 */
public record PresetFilter(
    String nameContains, AuthorFilter author, UUID viewerId, UUID catalogItemId) {

  /** Autoria pedida na lista. */
  public enum AuthorFilter {
    /** Presets do usuário que consulta. */
    MINE,
    /** Presets do sistema. */
    SYSTEM,
    /** Presets de outros professores. */
    OTHERS
  }

  public PresetFilter {
    nameContains = nameContains == null || nameContains.isBlank() ? null : nameContains.strip();
  }
}
