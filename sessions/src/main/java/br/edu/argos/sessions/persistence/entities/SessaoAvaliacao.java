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
}
