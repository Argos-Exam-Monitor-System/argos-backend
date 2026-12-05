package br.edu.argos.sessions.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Dados informados pelo professor ao criar a sessão (RF-11). */
public record SessionDraft(
    String title, String classGroup, String description, Instant deadline, UUID presetId) {

  public SessionDraft {
    Objects.requireNonNull(title, "title");
    Objects.requireNonNull(classGroup, "classGroup");
    Objects.requireNonNull(deadline, "deadline");
    Objects.requireNonNull(presetId, "presetId");
  }
}
