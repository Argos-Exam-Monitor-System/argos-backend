package br.edu.argos.sessions.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "itens_preset")
public class ItemPreset {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "preset_id", nullable = false)
  private UUID presetId;

  @Column(name = "catalogo_item_id")
  private UUID catalogoItemId;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "tipo_item_livre", columnDefinition = "tipo_item_livre")
  private TipoItemLivre tipoItemLivre;

  @Column(name = "valor_livre", length = 255)
  private String valorLivre;

  protected ItemPreset() {}
}
