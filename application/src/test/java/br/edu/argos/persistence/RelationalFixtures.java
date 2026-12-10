package br.edu.argos.persistence;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

public final class RelationalFixtures {

  static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-02T13:00:00.123456Z");
  static final String HASH = "a".repeat(64);

  private final JdbcTemplate jdbc;

  public RelationalFixtures(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public UUID user() {
    UUID id = UUID.randomUUID();
    return user(id.toString(), id.toString().substring(0, 30), null);
  }

  UUID user(String subject, String registration, String email) {
    return insert(
        """
        INSERT INTO usuarios (id, identity_subject, matricula, nome_completo, email, criado_em)
        VALUES (?, ?, ?, 'Usuário Exemplo', ?, ?)
        """,
        subject,
        registration,
        email,
        NOW);
  }

  public UUID computer() {
    return computer(UUID.randomUUID().toString());
  }

  UUID computer(String hash) {
    return insert(
        """
        INSERT INTO computadores (id, identificador_hash, nome_host, criado_em)
        VALUES (?, ?, 'host-exemplo', ?)
        """,
        hash,
        NOW);
  }

  public UUID preset() {
    return insert(
        """
        INSERT INTO presets_blacklist (id, nome, autor_tipo, criado_em)
        VALUES (?, 'Preset exemplo', 'sistema', ?)
        """,
        NOW);
  }

  UUID catalogItem() {
    return insert(
        """
        INSERT INTO catalogo_itens_blacklist (id, nome, categoria, regras, ativo, criado_em)
        VALUES (?, 'Editor exemplo', 'programa', '{"nome":"editor.exe"}'::json, true, ?)
        """,
        NOW);
  }

  UUID presetItem(UUID presetId, UUID catalogId, String freeType, String freeValue) {
    return insert(
        """
        INSERT INTO itens_preset (id, preset_id, catalogo_item_id, tipo_item_livre, valor_livre)
        VALUES (?, ?, ?, ?::tipo_item_livre, ?)
        """,
        presetId,
        catalogId,
        freeType,
        freeValue);
  }

  public UUID session(UUID professorId, UUID presetId) {
    return session(professorId, presetId, "criada", UUID.randomUUID().toString(), NOW);
  }

  UUID session(
      UUID professorId, UUID presetId, String status, String codeHash, OffsetDateTime deadline) {
    return insert(
        """
        INSERT INTO sessoes_avaliacao (id, professor_id, preset_id, titulo_avaliacao, turma,
            status, horario_limite, codigo_acesso_hash, codigo_acesso_gerado_em,
            blacklist_versao_atual, criado_em)
        VALUES (?, ?, ?, 'Avaliação exemplo', 'Turma exemplo', ?::status_sessao_avaliacao, ?,
            ?, ?, 1, ?)
        """,
        professorId,
        presetId,
        status,
        deadline,
        codeHash,
        NOW,
        NOW);
  }

  UUID blacklistVersion(UUID sessionId, int version, String content) {
    return insert(
        """
        INSERT INTO versoes_blacklist_sessao (id, sessao_id, versao, conteudo, assinatura, criado_em)
        VALUES (?, ?, ?, ?::json, 'assinatura-de-teste', ?)
        """,
        sessionId,
        version,
        content,
        NOW);
  }

  public UUID participation(UUID sessionId, UUID userId) {
    return insert(
        """
        INSERT INTO participacoes (id, sessao_id, participante_id, status_participacao,
            aviso_aceito_em, ingresso_tardio, criado_em)
        VALUES (?, ?, ?, 'confirmado', ?, false, ?)
        """,
        sessionId,
        userId,
        NOW,
        NOW);
  }

  public UUID connection(UUID participationId, UUID computerId) {
    return insert(
        """
        INSERT INTO conexoes (id, participacao_id, computador_id, sistema_operacional, conta_so,
            conta_so_divergente, status_conexao, ingressado_em, ultimo_numero_sequencia)
        VALUES (?, ?, ?, 'Linux', 'conta-exemplo', false, 'online', ?, 0)
        """,
        participationId,
        computerId,
        NOW);
  }

  public UUID event(UUID connectionId, long sequence) {
    UUID id = UUID.randomUUID();
    event(id, connectionId, "cliente", sequence, HASH);
    return id;
  }

  public void event(UUID id, UUID connectionId, String origin, Long sequence, String signature) {
    event(id, connectionId, origin, sequence, signature, null);
  }

  /** Evento com o print (V4, SPEC-015 P-07): {@code evidenceId} com o hash de exemplo. */
  void event(
      UUID id, UUID connectionId, String origin, Long sequence, String signature, UUID evidenceId) {
    insertEvent(
        id,
        connectionId,
        origin,
        sequence,
        signature,
        evidenceId,
        evidenceId == null ? null : HASH);
  }

  /** Evento do cliente com os campos do print informados um a um (V4). */
  void evidenceFields(UUID connectionId, long sequence, UUID evidenceId, String evidenceSha256) {
    insertEvent(
        UUID.randomUUID(), connectionId, "cliente", sequence, HASH, evidenceId, evidenceSha256);
  }

  private void insertEvent(
      UUID id,
      UUID connectionId,
      String origin,
      Long sequence,
      String signature,
      UUID evidenceId,
      String evidenceSha256) {
    jdbc.update(
        """
        INSERT INTO eventos (id, conexao_id, origem, numero_sequencia, tipo_evento,
            classificacao, dados_evento, ocorrido_em, recebido_em, assinatura,
            divergencia_classificacao, evidencia_id, evidencia_sha256)
        VALUES (?, ?, ?::tipo_origem_evento, ?, 'evento_exemplo', 'registro',
            '{}'::json, ?, ?, ?, false, ?, ?)
        """,
        id,
        connectionId,
        origin,
        sequence,
        NOW,
        NOW,
        signature,
        evidenceId,
        evidenceSha256);
  }

  public UUID evidence(UUID eventId, String hash) {
    return insert(
        """
        INSERT INTO evidencias (id, evento_id, sha256, storage_key, status_evidencia, criado_em)
        VALUES (?, ?, ?, ?, 'pendente', ?)
        """,
        eventId,
        hash,
        "evidencias/exemplo/" + UUID.randomUUID(),
        NOW);
  }

  public UUID report(UUID sessionId, UUID participationId, UUID requesterId, String type) {
    return insert(
        """
        INSERT INTO relatorios (id, sessao_id, participacao_id, solicitado_por_id,
            tipo_relatorio, status_geracao, solicitado_em)
        VALUES (?, ?, ?, ?, ?::tipo_relatorio, 'pendente', ?)
        """,
        sessionId,
        participationId,
        requesterId,
        type,
        NOW);
  }

  UUID standaloneSession() {
    return session(user(), preset());
  }

  UUID standaloneConnection() {
    UUID participationId = participation(standaloneSession(), user());
    return connection(participationId, computer());
  }

  private UUID insert(String sql, Object... values) {
    UUID id = UUID.randomUUID();
    var args = new Object[values.length + 1];
    args[0] = id;
    System.arraycopy(values, 0, args, 1, values.length);
    jdbc.update(sql, args);
    return id;
  }
}
