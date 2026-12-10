package br.edu.argos.presets.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Itens que compõem a blacklist de uma sessão: os do preset escolhido e os sinais gerais, sempre
 * ativos (RN-19; SPEC-011, seção 7.6). A sessão guarda a cópia; editar o preset depois não a muda
 * (PT-PD-08).
 */
public interface PresetBlacklistSource {

  /**
   * Itens do preset, vazio quando ele não existe ou foi excluído. Itens do catálogo inativos ficam
   * de fora. Ordem: itens do catálogo por categoria e nome, depois os livres por tipo e valor.
   */
  Optional<List<BlacklistEntry>> findUsablePresetItems(UUID presetId);

  /** Sinais gerais ativos do catálogo, por nome. */
  List<BlacklistEntry> generalSignals();
}
