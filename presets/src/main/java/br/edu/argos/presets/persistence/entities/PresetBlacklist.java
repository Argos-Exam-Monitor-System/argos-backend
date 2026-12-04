package br.edu.argos.presets.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "presets_blacklist")
public class PresetBlacklist {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "nome", nullable = false, length = 150)
  private String nome;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "autor_tipo", nullable = false, columnDefinition = "tipo_autor_preset")
  private TipoAutorPreset autorTipo;

  @Column(name = "autor_id")
  private UUID autorId;

  @Column(name = "origem_preset_id")
  private UUID origemPresetId;

  @Column(name = "criado_em", nullable = false)
  private Instant criadoEm;

  @Column(name = "atualizado_em")
  private Instant atualizadoEm;

  @Column(name = "excluido_em")
  private Instant excluidoEm;

  protected PresetBlacklist() {}

  public PresetBlacklist(
      UUID id,
      String nome,
      TipoAutorPreset autorTipo,
      UUID autorId,
      UUID origemPresetId,
      Instant criadoEm,
      Instant atualizadoEm,
      Instant excluidoEm) {
    this.id = id;
    this.nome = nome;
    this.autorTipo = autorTipo;
    this.autorId = autorId;
    this.origemPresetId = origemPresetId;
    this.criadoEm = criadoEm;
    this.atualizadoEm = atualizadoEm;
    this.excluidoEm = excluidoEm;
  }

  /** Campos que a edição e a exclusão lógica alteram; autor, origem e criação não mudam. */
  public void update(String nome, Instant atualizadoEm, Instant excluidoEm) {
    this.nome = nome;
    this.atualizadoEm = atualizadoEm;
    this.excluidoEm = excluidoEm;
  }

  public UUID getId() {
    return id;
  }

  public String getNome() {
    return nome;
  }

  public TipoAutorPreset getAutorTipo() {
    return autorTipo;
  }

  public UUID getAutorId() {
    return autorId;
  }

  public UUID getOrigemPresetId() {
    return origemPresetId;
  }

  public Instant getCriadoEm() {
    return criadoEm;
  }

  public Instant getAtualizadoEm() {
    return atualizadoEm;
  }

  public Instant getExcluidoEm() {
    return excluidoEm;
  }
}
