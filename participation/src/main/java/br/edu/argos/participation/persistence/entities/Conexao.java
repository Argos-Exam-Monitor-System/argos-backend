package br.edu.argos.participation.persistence.entities;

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
@Table(name = "conexoes")
public class Conexao {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "participacao_id", nullable = false)
  private UUID participacaoId;

  @Column(name = "computador_id", nullable = false)
  private UUID computadorId;

  @Column(name = "sistema_operacional", nullable = false, length = 50)
  private String sistemaOperacional;

  @Column(name = "conta_so", nullable = false, length = 100)
  private String contaSo;

  @Column(name = "conta_so_divergente", nullable = false)
  private boolean contaSoDivergente;

  @JdbcType(PostgreSQLJsonPGObjectJsonType.class)
  @Column(name = "situacao_inicial", columnDefinition = "json")
  private String situacaoInicial;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "status_conexao", nullable = false, columnDefinition = "tipo_status_conexao")
  private TipoStatusConexao statusConexao;

  @Column(name = "troca_autorizada_por_id")
  private UUID trocaAutorizadaPorId;

  @Column(name = "ingressado_em", nullable = false)
  private Instant ingressadoEm;

  @Column(name = "visto_por_ultimo_em")
  private Instant vistoPorUltimoEm;

  @Column(name = "ultimo_numero_sequencia", nullable = false)
  private long ultimoNumeroSequencia;

  @Column(name = "encerrado_em")
  private Instant encerradoEm;

  protected Conexao() {}

  public Conexao(UUID id, UUID participacaoId, UUID computadorId, Instant ingressadoEm) {
    this.id = id;
    this.participacaoId = participacaoId;
    this.computadorId = computadorId;
    this.ingressadoEm = ingressadoEm;
  }

  public UUID getId() {
    return id;
  }

  public UUID getParticipacaoId() {
    return participacaoId;
  }

  public UUID getComputadorId() {
    return computadorId;
  }

  public String getSistemaOperacional() {
    return sistemaOperacional;
  }

  public void setSistemaOperacional(String sistemaOperacional) {
    this.sistemaOperacional = sistemaOperacional;
  }

  public String getContaSo() {
    return contaSo;
  }

  public void setContaSo(String contaSo) {
    this.contaSo = contaSo;
  }

  public boolean isContaSoDivergente() {
    return contaSoDivergente;
  }

  public void setContaSoDivergente(boolean contaSoDivergente) {
    this.contaSoDivergente = contaSoDivergente;
  }

  public String getSituacaoInicial() {
    return situacaoInicial;
  }

  public void setSituacaoInicial(String situacaoInicial) {
    this.situacaoInicial = situacaoInicial;
  }

  public TipoStatusConexao getStatusConexao() {
    return statusConexao;
  }

  public void setStatusConexao(TipoStatusConexao statusConexao) {
    this.statusConexao = statusConexao;
  }

  public UUID getTrocaAutorizadaPorId() {
    return trocaAutorizadaPorId;
  }

  public void setTrocaAutorizadaPorId(UUID trocaAutorizadaPorId) {
    this.trocaAutorizadaPorId = trocaAutorizadaPorId;
  }

  public Instant getIngressadoEm() {
    return ingressadoEm;
  }

  public Instant getVistoPorUltimoEm() {
    return vistoPorUltimoEm;
  }

  public void setVistoPorUltimoEm(Instant vistoPorUltimoEm) {
    this.vistoPorUltimoEm = vistoPorUltimoEm;
  }

  public long getUltimoNumeroSequencia() {
    return ultimoNumeroSequencia;
  }

  public void setUltimoNumeroSequencia(long ultimoNumeroSequencia) {
    this.ultimoNumeroSequencia = ultimoNumeroSequencia;
  }

  public Instant getEncerradoEm() {
    return encerradoEm;
  }

  public void setEncerradoEm(Instant encerradoEm) {
    this.encerradoEm = encerradoEm;
  }
}
