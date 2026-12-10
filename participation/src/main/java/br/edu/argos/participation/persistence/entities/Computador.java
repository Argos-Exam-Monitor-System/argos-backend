package br.edu.argos.participation.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "computadores")
public class Computador {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "identificador_hash", nullable = false, unique = true, length = 100)
  private String identificadorHash;

  @Column(name = "nome_host", nullable = false, length = 100)
  private String nomeHost;

  @Column(name = "criado_em", nullable = false)
  private Instant criadoEm;

  protected Computador() {}

  public UUID getId() {
    return id;
  }

  public String getIdentificadorHash() {
    return identificadorHash;
  }

  public String getNomeHost() {
    return nomeHost;
  }

  public void setNomeHost(String nomeHost) {
    this.nomeHost = nomeHost;
  }

  public Instant getCriadoEm() {
    return criadoEm;
  }
}
