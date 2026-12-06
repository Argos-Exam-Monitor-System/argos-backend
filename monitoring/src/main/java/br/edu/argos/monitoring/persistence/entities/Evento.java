package br.edu.argos.monitoring.persistence.entities;

import br.edu.argos.monitoring.api.ReportEventReader.Classification;
import br.edu.argos.monitoring.api.ReportEventReader.Details;
import br.edu.argos.monitoring.api.ReportEventReader.Origin;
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
@Table(name = "eventos")
public class Evento {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "conexao_id", nullable = false)
  private UUID conexaoId;

  @Column(name = "numero_sequencia")
  private Long numeroSequencia;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "origem", nullable = false, columnDefinition = "tipo_origem_evento")
  private TipoOrigemEvento origem;

  @Column(name = "tipo_evento", nullable = false, length = 80)
  private String tipoEvento;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "classificacao", nullable = false, columnDefinition = "tipo_classificacao_evento")
  private TipoClassificacaoEvento classificacao;

  @Column(name = "item_blacklist", length = 150)
  private String itemBlacklist;

  @Column(name = "blacklist_versao")
  private Integer blacklistVersao;

  @JdbcType(PostgreSQLJsonPGObjectJsonType.class)
  @Column(name = "dados_evento", nullable = false, columnDefinition = "json")
  private String dadosEvento;

  @Column(name = "ocorrido_em", nullable = false)
  private Instant ocorridoEm;

  @Column(name = "recebido_em", nullable = false)
  private Instant recebidoEm;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "assinatura", length = 64)
  private String assinatura;

  @Column(name = "divergencia_classificacao", nullable = false)
  private boolean divergenciaClassificacao;

  @Column(name = "evidencia_id")
  private UUID evidenciaId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "evidencia_sha256", length = 64)
  private String evidenciaSha256;

  @Column(name = "analisado_em")
  private Instant analisadoEm;

  @Column(name = "analisado_por_id")
  private UUID analisadoPorId;

  protected Evento() {}

  public Evento(
      UUID id,
      UUID conexaoId,
      Long numeroSequencia,
      TipoOrigemEvento origem,
      String tipoEvento,
      TipoClassificacaoEvento classificacao,
      String dadosEvento,
      Instant ocorridoEm,
      Instant recebidoEm,
      String assinatura,
      boolean divergenciaClassificacao) {
    this.id = id;
    this.conexaoId = conexaoId;
    this.numeroSequencia = numeroSequencia;
    this.origem = origem;
    this.tipoEvento = tipoEvento;
    this.classificacao = classificacao;
    this.dadosEvento = dadosEvento;
    this.ocorridoEm = ocorridoEm;
    this.recebidoEm = recebidoEm;
    this.assinatura = assinatura;
    this.divergenciaClassificacao = divergenciaClassificacao;
  }

  public Details reportDetails() {
    return new Details(
        id,
        conexaoId,
        numeroSequencia,
        switch (origem) {
          case cliente -> Origin.CLIENT;
          case servidor -> Origin.SERVER;
        },
        tipoEvento,
        switch (classificacao) {
          case registro -> Classification.RECORD;
          case alerta -> Classification.ALERT;
        },
        itemBlacklist,
        ocorridoEm,
        recebidoEm,
        dadosEvento,
        analisadoEm,
        analisadoPorId);
  }
}
