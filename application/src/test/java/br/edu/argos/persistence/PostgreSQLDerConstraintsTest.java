package br.edu.argos.persistence;

import static br.edu.argos.persistence.RelationalFixtures.HASH;
import static br.edu.argos.persistence.RelationalFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class PostgreSQLDerConstraintsTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  private static JdbcTemplate jdbc;
  private static RelationalFixtures fixture;

  @BeforeAll
  static void migrate() {
    var dataSource =
        new DriverManagerDataSource(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    Flyway.configure().dataSource(dataSource).load().migrate();
    jdbc = new JdbcTemplate(dataSource);
    fixture = new RelationalFixtures(jdbc);
  }

  @Test
  @DisplayName("DER-001 — unicidade de subject, matrícula e email")
  void der001UsuariosUnicos() {
    fixture.user("subject-a", "A001", "alfa@example.invalid");
    fixture.user("subject-b", "B001", "beta@example.invalid");
    fixture.user();
    fixture.user();

    assertConstraint(
        "23505", "uq_usuarios_identity_subject", () -> fixture.user("subject-a", "C001", null));
    assertConstraint(
        "23505", "uq_usuarios_matricula", () -> fixture.user("subject-c", "A001", null));
    assertConstraint(
        "23505",
        "uq_usuarios_email",
        () -> fixture.user("subject-c", "C001", "alfa@example.invalid"));
  }

  @Test
  @DisplayName("DER-002 — unicidade de identificador de computador")
  void der002ComputadoresUnicos() {
    fixture.computer("identificador-a");
    fixture.computer("identificador-b");

    assertConstraint(
        "23505", "uq_computadores_identificador_hash", () -> fixture.computer("identificador-a"));
  }

  @Test
  @DisplayName("DER-003 — horário-limite e unicidade parcial da representação do código")
  void der003CodigoNasSessoesNaoFinalizadas() {
    UUID professor = fixture.user();
    UUID preset = fixture.preset();
    UUID active = fixture.session(professor, preset, "em_andamento", "hash-a", NOW);
    UUID other = fixture.session(professor, preset, "criada", "hash-b", NOW);
    UUID finished = fixture.session(professor, preset, "finalizada", "hash-a", NOW);
    String index = "uq_sessoes_avaliacao_codigo_nao_finalizada";

    assertNotNullViolation(
        "sessoes_avaliacao",
        "horario_limite",
        () -> fixture.session(professor, preset, "criada", "hash-c", null));
    assertConstraint(
        "23505", index, () -> fixture.session(professor, preset, "criada", "hash-a", NOW));
    assertConstraint(
        "23505",
        index,
        () -> jdbc.update("UPDATE sessoes_avaliacao SET status = 'criada' WHERE id = ?", finished));
    assertConstraint(
        "23505",
        index,
        () ->
            jdbc.update(
                "UPDATE sessoes_avaliacao SET codigo_acesso_hash = 'hash-a' WHERE id = ?", other));
    assertThat(
            jdbc.update("UPDATE sessoes_avaliacao SET status = 'finalizada' WHERE id = ?", active))
        .isOne();
    fixture.session(professor, preset, "criada", "hash-a", NOW);
  }

  @Test
  @DisplayName("DER-004 — uma participação por sessão e participante")
  void der004ParticipacaoUnicaPorSessao() {
    UUID session = fixture.standaloneSession();
    UUID student = fixture.user();
    fixture.participation(session, student);
    fixture.participation(fixture.standaloneSession(), student);
    fixture.participation(session, fixture.user());

    assertConstraint(
        "23505",
        "uq_participacoes_sessao_participante",
        () -> fixture.participation(session, student));
  }

  @Test
  @DisplayName("DER-005 — conexão exige participação e computador válidos")
  void der005VinculosObrigatoriosDaConexao() {
    UUID participation = fixture.participation(fixture.standaloneSession(), fixture.user());
    UUID computer = fixture.computer();
    fixture.connection(participation, computer);
    fixture.connection(participation, fixture.computer());

    assertNotNullViolation("conexoes", "participacao_id", () -> fixture.connection(null, computer));
    assertNotNullViolation(
        "conexoes", "computador_id", () -> fixture.connection(participation, null));
    assertConstraint(
        "23503",
        "fk_conexoes_participacao_id",
        () -> fixture.connection(UUID.randomUUID(), computer));
    assertConstraint(
        "23503",
        "fk_conexoes_computador_id",
        () -> fixture.connection(participation, UUID.randomUUID()));
  }

  @Test
  @DisplayName("DER-006 — sequência por conexão e campos condicionais da PD-01 e da V4")
  void der006SequenciaDosEventos() {
    UUID connection = fixture.standaloneConnection();
    long sequence = 4_294_967_296L;
    fixture.event(connection, sequence);
    fixture.event(fixture.standaloneConnection(), sequence);

    assertConstraint(
        "23505", "uq_eventos_conexao_sequencia", () -> fixture.event(connection, sequence));
    for (int serverEvent = 0; serverEvent < 2; serverEvent++) {
      fixture.event(UUID.randomUUID(), connection, "servidor", null, null);
    }

    String check = "ck_eventos_campos_por_origem";
    assertConstraint(
        "23514", check, () -> fixture.event(UUID.randomUUID(), connection, "cliente", null, HASH));
    assertConstraint(
        "23514",
        check,
        () -> fixture.event(UUID.randomUUID(), connection, "servidor", sequence + 1, null));
    assertConstraint(
        "23514", check, () -> fixture.event(UUID.randomUUID(), connection, "servidor", null, HASH));

    // V4 (SPEC-015, P-02): evento do cliente sem HMAC depois de reinício sem rede (PT-PD-06).
    fixture.event(UUID.randomUUID(), connection, "cliente", sequence + 1, null);
    // V4 (SPEC-015, P-07): o print só existe no evento do cliente, com id e hash juntos.
    fixture.event(UUID.randomUUID(), connection, "cliente", sequence + 2, HASH, UUID.randomUUID());
    assertConstraint(
        "23514",
        check,
        () ->
            fixture.event(
                UUID.randomUUID(), connection, "servidor", null, null, UUID.randomUUID()));
    assertConstraint(
        "23514",
        "ck_eventos_evidencia_completa",
        () -> fixture.evidenceFields(connection, sequence + 3, UUID.randomUUID(), null));
    assertConstraint(
        "23514",
        "ck_eventos_evidencia_completa",
        () -> fixture.evidenceFields(connection, sequence + 3, null, HASH));
  }

  @Test
  @DisplayName("DER-007 — UUID fornecido pelo cliente é a chave primária")
  void der007UuidDoClientePreservado() {
    UUID connection = fixture.standaloneConnection();
    UUID clientEvent = UUID.randomUUID();
    fixture.event(clientEvent, connection, "cliente", 1L, HASH);

    assertConstraint(
        "23505", "pk_eventos", () -> fixture.event(clientEvent, connection, "cliente", 2L, HASH));
    assertNotNullViolation(
        "eventos", "id", () -> fixture.event(null, connection, "cliente", 2L, HASH));
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM eventos WHERE id = ? AND numero_sequencia = 1",
                Integer.class,
                clientEvent))
        .isOne();
  }

  @Test
  @DisplayName("DER-008 — uma evidência por evento; SHA-256 repetido permitido (PD-07)")
  void der008EvidenciaUnicaPorEvento() {
    UUID connection = fixture.standaloneConnection();
    UUID firstEvent = fixture.event(connection, 1L);
    UUID secondEvent = fixture.event(connection, 2L);
    UUID first = fixture.evidence(firstEvent, HASH);
    UUID second = fixture.evidence(secondEvent, HASH);

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM evidencias WHERE id IN (?, ?) AND sha256 = ?",
                Integer.class,
                first,
                second,
                HASH))
        .isEqualTo(2);
    assertNotNullViolation("evidencias", "evento_id", () -> fixture.evidence(null, HASH));
    assertConstraint(
        "23503", "fk_evidencias_evento_id", () -> fixture.evidence(UUID.randomUUID(), HASH));
    assertConstraint(
        "23505", "uq_evidencias_evento_id", () -> fixture.evidence(firstEvent, "b".repeat(64)));
  }

  @Test
  @DisplayName("DER-009 — versão única dentro de cada sessão")
  void der009VersaoDaBlacklistPorSessao() {
    UUID session = fixture.standaloneSession();
    fixture.blacklistVersion(session, 1, "{}");
    fixture.blacklistVersion(session, 2, "{}");
    fixture.blacklistVersion(fixture.standaloneSession(), 1, "{}");

    assertConstraint(
        "23505",
        "uq_versoes_blacklist_sessao_versao",
        () -> fixture.blacklistVersion(session, 1, "{}"));
  }

  @Test
  @DisplayName("DER-010 — item de catálogo ou item livre completo")
  void der010OrigemDoItemDoPreset() {
    UUID preset = fixture.preset();
    UUID catalog = fixture.catalogItem();
    fixture.presetItem(preset, catalog, null, null);
    fixture.presetItem(preset, null, "dominio_url", "exemplo.invalid");

    String check = "ck_itens_preset_origem";
    assertConstraint("23514", check, () -> fixture.presetItem(preset, null, null, null));
    assertConstraint(
        "23514", check, () -> fixture.presetItem(preset, catalog, "programa", "app.exe"));
    assertConstraint("23514", check, () -> fixture.presetItem(preset, catalog, "programa", null));
    assertConstraint("23514", check, () -> fixture.presetItem(preset, catalog, null, "app.exe"));
    assertConstraint("23514", check, () -> fixture.presetItem(preset, null, null, "app.exe"));
    assertConstraint("23514", check, () -> fixture.presetItem(preset, null, "programa", null));
  }

  @Test
  @DisplayName("DER-011 — relatório individual exige participação válida")
  void der011ParticipacaoDoRelatorioIndividual() {
    UUID session = fixture.standaloneSession();
    UUID requester = fixture.user();
    UUID participation = fixture.participation(session, fixture.user());
    fixture.report(session, null, requester, "geral");
    fixture.report(session, participation, requester, "individual");

    assertConstraint(
        "23514",
        "ck_relatorios_individual_participacao",
        () -> fixture.report(session, null, requester, "individual"));
    assertConstraint(
        "23503",
        "fk_relatorios_participacao_id",
        () -> fixture.report(session, UUID.randomUUID(), requester, "individual"));
  }

  @Test
  @DisplayName("DER-012 — chaves estrangeiras protegem os registros históricos")
  void der012IntegridadeReferencialSemCascata() {
    UUID professor = fixture.user();
    UUID preset = fixture.preset();
    UUID session = fixture.session(professor, preset);
    UUID participation = fixture.participation(session, fixture.user());
    UUID computer = fixture.computer();
    UUID connection = fixture.connection(participation, computer);
    UUID event = fixture.event(connection, 1L);
    UUID evidence = fixture.evidence(event, HASH);

    assertProtected("usuarios", professor, "fk_sessoes_avaliacao_professor_id");
    assertProtected("presets_blacklist", preset, "fk_sessoes_avaliacao_preset_id");
    assertProtected("sessoes_avaliacao", session, "fk_participacoes_sessao_id");
    assertProtected("participacoes", participation, "fk_conexoes_participacao_id");
    assertProtected("computadores", computer, "fk_conexoes_computador_id");
    assertProtected("conexoes", connection, "fk_eventos_conexao_id");
    assertProtected("eventos", event, "fk_evidencias_evento_id");

    assertThat(
            jdbc.queryForList(
                """
        SELECT confdeltype::text FROM pg_constraint
        WHERE contype = 'f' AND connamespace = 'public'::regnamespace
        """,
                String.class))
        .hasSize(23) // Inclui a referência de origem do aviso (V7).
        .allMatch(action -> action.equals("a") || action.equals("r"));
    assertThat(
            jdbc.queryForObject(
                "SELECT evento_id FROM evidencias WHERE id = ?", UUID.class, evidence))
        .isEqualTo(event);
    UUID unreferenced = fixture.preset();
    assertThat(jdbc.update("DELETE FROM presets_blacklist WHERE id = ?", unreferenced)).isOne();
  }

  @Test
  @DisplayName("PD-08 — exclusão lógica e cópia histórica das regras")
  void pd08ConteudoDaVersaoIndependeDoPreset() {
    UUID preset = fixture.preset();
    UUID item = fixture.presetItem(preset, null, "programa", "anterior.exe");
    UUID session = fixture.session(fixture.user(), preset);
    String snapshot =
        """
        {"programas":["anterior.exe"]}
        """;
    UUID version = fixture.blacklistVersion(session, 1, snapshot);

    jdbc.update("UPDATE itens_preset SET valor_livre = 'novo.exe' WHERE id = ?", item);
    jdbc.update("UPDATE presets_blacklist SET excluido_em = ? WHERE id = ?", NOW, preset);

    assertThat(
            jdbc.queryForObject(
                """
        SELECT v.conteudo::text
        FROM versoes_blacklist_sessao v
        JOIN sessoes_avaliacao s ON s.id = v.sessao_id
        JOIN presets_blacklist p ON p.id = s.preset_id
        WHERE v.id = ? AND p.excluido_em = ?
        """,
                String.class,
                version,
                NOW))
        .isEqualTo(snapshot);
  }

  private static void assertProtected(String table, UUID id, String constraint) {
    assertConstraint(
        "23503", constraint, () -> jdbc.update("DELETE FROM " + table + " WHERE id = ?", id));
  }

  private static void assertConstraint(String sqlState, String constraint, ThrowingCallable write) {
    assertPgViolation(
        sqlState,
        write,
        error -> assertThat(error.getServerErrorMessage().getConstraint()).isEqualTo(constraint));
  }

  private static void assertNotNullViolation(String table, String column, ThrowingCallable write) {
    assertPgViolation(
        "23502",
        write,
        error -> {
          assertThat(error.getServerErrorMessage().getTable()).isEqualTo(table);
          assertThat(error.getServerErrorMessage().getColumn()).isEqualTo(column);
        });
  }

  private static void assertPgViolation(
      String sqlState,
      ThrowingCallable write,
      java.util.function.Consumer<PSQLException> assertion) {
    // Each JDBC call uses an autocommit connection, including writes PostgreSQL rejects.
    assertThatThrownBy(write)
        .rootCause()
        .isInstanceOfSatisfying(
            PSQLException.class,
            error -> {
              assertThat(error.getSQLState()).isEqualTo(sqlState);
              assertThat(error.getServerErrorMessage()).isNotNull();
              assertion.accept(error);
            });
  }
}
