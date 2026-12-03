package br.edu.argos.presets.usecases;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Instante das gravações, na precisão do {@code TIMESTAMPTZ} do PostgreSQL. Sem o corte, a resposta
 * da escrita mostraria nanossegundos que a leitura seguinte não tem.
 */
final class PresetClock {

  private PresetClock() {}

  static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MICROS);
  }
}
