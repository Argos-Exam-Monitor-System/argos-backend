package br.edu.argos.sessions.persistence.entities;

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
}
