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
@Table(name = "sessoes_avaliacao")
public class SessaoAvaliacao {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "professor_id", nullable = false)
  private UUID professorId;

  @Column(name = "preset_id", nullable = false)
  private UUID presetId;

  @Column(name = "titulo_avaliacao", nullable = false, length = 200)
  private String tituloAvaliacao;

  @Column(name = "turma", nullable = false, length = 100)
  private String turma;

  @Column(name = "descricao", columnDefinition = "text")
  private String descricao;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "status", nullable = false, columnDefinition = "status_sessao_avaliacao")
  private StatusSessaoAvaliacao status;

  @Column(name = "horario_limite", nullable = false)
  private Instant horarioLimite;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "tipo_encerramento", columnDefinition = "tipo_encerramento_sessao")
  private TipoEncerramentoSessao tipoEncerramento;

  @Column(name = "codigo_acesso_hash", nullable = false, length = 255)
  private String codigoAcessoHash;

  @Column(name = "codigo_acesso_gerado_em", nullable = false)
  private Instant codigoAcessoGeradoEm;

  @Column(name = "blacklist_versao_atual", nullable = false)
  private int blacklistVersaoAtual;

  @Column(name = "criado_em", nullable = false)
  private Instant criadoEm;

  @Column(name = "iniciado_em")
  private Instant iniciadoEm;

  @Column(name = "finalizado_em")
  private Instant finalizadoEm;

  protected SessaoAvaliacao() {}

  public SessaoAvaliacao(UUID id, UUID professorId, Instant criadoEm) {
    this.id = id;
    this.professorId = professorId;
    this.criadoEm = criadoEm;
  }

  /** Copia o estado mutável da sessão; id, professor e criação não mudam. */
  public void update(
      UUID presetId,
      String tituloAvaliacao,
      String turma,
      String descricao,
      StatusSessaoAvaliacao status,
      Instant horarioLimite,
      TipoEncerramentoSessao tipoEncerramento,
      String codigoAcessoHash,
      Instant codigoAcessoGeradoEm,
      int blacklistVersaoAtual,
      Instant iniciadoEm,
      Instant finalizadoEm) {
    this.presetId = presetId;
    this.tituloAvaliacao = tituloAvaliacao;
    this.turma = turma;
    this.descricao = descricao;
    this.status = status;
    this.horarioLimite = horarioLimite;
    this.tipoEncerramento = tipoEncerramento;
    this.codigoAcessoHash = codigoAcessoHash;
    this.codigoAcessoGeradoEm = codigoAcessoGeradoEm;
    this.blacklistVersaoAtual = blacklistVersaoAtual;
    this.iniciadoEm = iniciadoEm;
    this.finalizadoEm = finalizadoEm;
  }

  public UUID getId() {
    return id;
  }

  public UUID getProfessorId() {
    return professorId;
  }

  public UUID getPresetId() {
    return presetId;
  }

  public String getTituloAvaliacao() {
    return tituloAvaliacao;
  }

  public String getTurma() {
    return turma;
  }

  public String getDescricao() {
    return descricao;
  }

  public StatusSessaoAvaliacao getStatus() {
    return status;
  }

  public Instant getHorarioLimite() {
    return horarioLimite;
  }

  public TipoEncerramentoSessao getTipoEncerramento() {
    return tipoEncerramento;
  }

  public String getCodigoAcessoHash() {
    return codigoAcessoHash;
  }

  public Instant getCodigoAcessoGeradoEm() {
    return codigoAcessoGeradoEm;
  }

  public int getBlacklistVersaoAtual() {
    return blacklistVersaoAtual;
  }

  public Instant getCriadoEm() {
    return criadoEm;
  }

  public Instant getIniciadoEm() {
    return iniciadoEm;
  }

  public Instant getFinalizadoEm() {
    return finalizadoEm;
  }
}
