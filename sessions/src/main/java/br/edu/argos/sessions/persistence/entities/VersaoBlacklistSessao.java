package br.edu.argos.sessions.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLJsonPGObjectJsonType;

@Entity
@Table(name = "versoes_blacklist_sessao")
public class VersaoBlacklistSessao {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "sessao_id", nullable = false)
  private UUID sessaoId;

  @Column(name = "versao", nullable = false)
  private int versao;

  @JdbcType(PostgreSQLJsonPGObjectJsonType.class)
  @Column(name = "conteudo", nullable = false, columnDefinition = "json")
  private String conteudo;

  @Column(name = "assinatura", nullable = false, length = 512)
  private String assinatura;

  @Column(name = "criado_em", nullable = false)
  private Instant criadoEm;

  protected VersaoBlacklistSessao() {}

  public VersaoBlacklistSessao(
      UUID id, UUID sessaoId, int versao, String conteudo, String assinatura, Instant criadoEm) {
    this.id = id;
    this.sessaoId = sessaoId;
    this.versao = versao;
    this.conteudo = conteudo;
    this.assinatura = assinatura;
    this.criadoEm = criadoEm;
  }

  public UUID getId() {
    return id;
  }

  public UUID getSessaoId() {
    return sessaoId;
  }

  public int getVersao() {
    return versao;
  }

  public String getConteudo() {
    return conteudo;
  }

  public String getAssinatura() {
    return assinatura;
  }

  public Instant getCriadoEm() {
    return criadoEm;
  }

  /** Assinatura gravada na primeira entrega ao cliente (SPEC-011, P-01; SPEC-014, Q-09). */
  public void setAssinatura(String assinatura) {
    this.assinatura = assinatura;
  }
}
