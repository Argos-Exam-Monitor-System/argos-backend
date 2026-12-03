package br.edu.argos.persistence.report;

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
}
