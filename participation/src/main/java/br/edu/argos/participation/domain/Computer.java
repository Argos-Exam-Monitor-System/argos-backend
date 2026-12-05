package br.edu.argos.participation.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Computador do laboratório, identificado pelo hash enviado pelo cliente (RF-06, RN-03; DER-002).
 */
public record Computer(UUID id, String idHash, String hostname, Instant createdAt) {

  public Computer {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(idHash, "idHash");
    Objects.requireNonNull(hostname, "hostname");
    Objects.requireNonNull(createdAt, "createdAt");
  }

  public static Computer identify(String idHash, String hostname, Instant now) {
    return new Computer(UUID.randomUUID(), idHash, hostname, now);
  }
}
