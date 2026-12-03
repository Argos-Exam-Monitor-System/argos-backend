package br.edu.argos.evidence.persistence.entities;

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
@Table(name = "evidencias")
public class Evidencia {

  @Id
  @Column(name = "id", nullable = false)
  private UUID id;

  @Column(name = "evento_id", nullable = false, unique = true)
  private UUID eventoId;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "sha256", nullable = false, length = 64)
  private String sha256;

  @Column(name = "storage_key", nullable = false, length = 500)
  private String storageKey;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(name = "status_evidencia", nullable = false, columnDefinition = "status_evidencia")
  private StatusEvidencia statusEvidencia;

  @Column(name = "tamanho_bytes")
  private Integer tamanhoBytes;

  @Column(name = "recebida_em")
  private Instant recebidaEm;

  @Column(name = "criado_em", nullable = false)
  private Instant criadoEm;

  protected Evidencia() {}
}
