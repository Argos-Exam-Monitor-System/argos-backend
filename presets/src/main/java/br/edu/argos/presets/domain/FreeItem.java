package br.edu.argos.presets.domain;

import java.util.Objects;

/** Item livre de preset (RF-08). */
public record FreeItem(FreeItemType type, String value) {

  public FreeItem {
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(value, "value");
  }
}
