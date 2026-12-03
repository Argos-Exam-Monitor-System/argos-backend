package br.edu.argos.persistence.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLJsonPGObjectJsonType;

@Entity
@Table(name = "auditoria")
public class Auditoria {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "usuario_id")
  private UUID usuarioId;

  @Column(name = "sessao_id")
  private UUID sessaoId;

  @Column(name = "acao", nullable = false, length = 80)
  private String acao;

  @Column(name = "entidade", nullable = false, length = 80)
  private String entidade;

  @Column(name = "entidade_id")
  private UUID entidadeId;

  @JdbcType(PostgreSQLJsonPGObjectJsonType.class)
  @Column(name = "detalhes", columnDefinition = "json")
  private String detalhes;

  @Column(name = "ocorrido_em", nullable = false)
  private Instant ocorridoEm;

  protected Auditoria() {}

  public Auditoria(
      UUID id,
      UUID usuarioId,
      UUID sessaoId,
      String acao,
      String entidade,
      UUID entidadeId,
      String detalhes,
      Instant ocorridoEm) {
    this.id = id;
    this.usuarioId = usuarioId;
    this.sessaoId = sessaoId;
    this.acao = acao;
    this.entidade = entidade;
    this.entidadeId = entidadeId;
    this.detalhes = detalhes;
    this.ocorridoEm = ocorridoEm;
  }
}
