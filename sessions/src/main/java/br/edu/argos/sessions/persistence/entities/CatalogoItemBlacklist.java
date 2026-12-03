package br.edu.argos.sessions.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.dialect.type.PostgreSQLJsonPGObjectJsonType;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "catalogo_itens_blacklist")
public class CatalogoItemBlacklist {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "nome", nullable = false, length = 150)
  private String nome;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "categoria", nullable = false, columnDefinition = "categoria_item_blacklist")
  private CategoriaItemBlacklist categoria;

  @JdbcType(PostgreSQLJsonPGObjectJsonType.class)
  @Column(name = "regras", nullable = false, columnDefinition = "json")
  private String regras;

  @Column(name = "ativo", nullable = false)
  private boolean ativo;

  @Column(name = "criado_em", nullable = false)
  private Instant criadoEm;

  protected CatalogoItemBlacklist() {}
}
