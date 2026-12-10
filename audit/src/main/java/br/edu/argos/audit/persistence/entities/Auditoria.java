package br.edu.argos.audit.persistence.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLJsonPGObjectJsonType;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Modelo da ação auditada e seu mapeamento JPA, conforme B3. */
@Immutable
@Entity
@Table(name = "auditoria")
public class Auditoria {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Cria uma ação com detalhes permitidos pelo ouvinte, sem modelo persistente duplicado. */
  public static Auditoria forAction(
      UUID id,
      UUID userId,
      UUID sessionId,
      String action,
      String entity,
      UUID entityId,
      Map<String, Object> details,
      Instant occurredAt) {
    return new Auditoria(
        id,
        userId,
        sessionId,
        action,
        entity,
        entityId,
        JSON.writeValueAsString(Map.copyOf(details)),
        occurredAt);
  }

  /** Conversão para o DTO exclusivamente na borda HTTP. */
  public Map<String, Object> detailsAsMap() {
    return detalhes == null
        ? Map.of()
        : JSON.readValue(detalhes, new TypeReference<Map<String, Object>>() {});
  }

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

  public UUID id() {
    return id;
  }

  public UUID userId() {
    return usuarioId;
  }

  public UUID sessionId() {
    return sessaoId;
  }

  public String action() {
    return acao;
  }

  public String entity() {
    return entidade;
  }

  public UUID entityId() {
    return entidadeId;
  }

  public String details() {
    return detalhes;
  }

  public Instant occurredAt() {
    return ocorridoEm;
  }
}
