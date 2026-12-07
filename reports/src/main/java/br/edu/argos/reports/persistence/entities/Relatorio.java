package br.edu.argos.reports.persistence.entities;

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

/**
 * Tabela {@code relatorios} da V2 (DER rev. 3; DER-011 pelo check do banco). Escrita só pelo módulo
 * {@code reports}: o pedido grava a linha e o consumo da conclusão, o estado (SPEC-022, seção 7.9).
 */
@Entity
@Table(name = "relatorios")
public class Relatorio {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "sessao_id", nullable = false)
  private UUID sessaoId;

  @Column(name = "participacao_id")
  private UUID participacaoId;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "tipo_relatorio", nullable = false, columnDefinition = "tipo_relatorio")
  private TipoRelatorio tipoRelatorio;

  @Column(name = "solicitado_por_id", nullable = false)
  private UUID solicitadoPorId;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "status_geracao", nullable = false, columnDefinition = "status_geracao_relatorio")
  private StatusGeracaoRelatorio statusGeracao;

  @Column(name = "solicitado_em", nullable = false)
  private Instant solicitadoEm;

  @Column(name = "processamento_iniciado_em")
  private Instant processamentoIniciadoEm;

  @Column(name = "gerado_em")
  private Instant geradoEm;

  @Column(name = "storage_key", length = 500)
  private String storageKey;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "sha256", length = 64)
  private String sha256;

  @Column(name = "paginas")
  private Integer paginas;

  @Column(name = "mensagem_erro", length = 500)
  private String mensagemErro;

  protected Relatorio() {}

  public Relatorio(
      UUID id,
      UUID sessaoId,
      UUID participacaoId,
      TipoRelatorio tipoRelatorio,
      UUID solicitadoPorId,
      StatusGeracaoRelatorio statusGeracao,
      Instant solicitadoEm) {
    this.id = id;
    this.sessaoId = sessaoId;
    this.participacaoId = participacaoId;
    this.tipoRelatorio = tipoRelatorio;
    this.solicitadoPorId = solicitadoPorId;
    this.statusGeracao = statusGeracao;
    this.solicitadoEm = solicitadoEm;
  }

  /** Estado e metadados da geração (seção 7.7, Q-09); o pedido não muda. */
  public void updateGeneration(
      StatusGeracaoRelatorio statusGeracao,
      Instant processamentoIniciadoEm,
      Instant geradoEm,
      String storageKey,
      String sha256,
      Integer paginas,
      String mensagemErro) {
    this.statusGeracao = statusGeracao;
    this.processamentoIniciadoEm = processamentoIniciadoEm;
    this.geradoEm = geradoEm;
    this.storageKey = storageKey;
    this.sha256 = sha256;
    this.paginas = paginas;
    this.mensagemErro = mensagemErro;
  }

  public UUID getId() {
    return id;
  }

  public UUID getSessaoId() {
    return sessaoId;
  }

  public UUID getParticipacaoId() {
    return participacaoId;
  }

  public TipoRelatorio getTipoRelatorio() {
    return tipoRelatorio;
  }

  public UUID getSolicitadoPorId() {
    return solicitadoPorId;
  }

  public StatusGeracaoRelatorio getStatusGeracao() {
    return statusGeracao;
  }

  public Instant getSolicitadoEm() {
    return solicitadoEm;
  }

  public Instant getProcessamentoIniciadoEm() {
    return processamentoIniciadoEm;
  }

  public Instant getGeradoEm() {
    return geradoEm;
  }

  public String getStorageKey() {
    return storageKey;
  }

  public String getSha256() {
    return sha256;
  }

  public Integer getPaginas() {
    return paginas;
  }

  public String getMensagemErro() {
    return mensagemErro;
  }
}
