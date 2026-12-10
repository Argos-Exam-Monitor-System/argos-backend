package br.edu.argos.persistence;

import static br.edu.argos.persistence.RelationalFixtures.HASH;
import static br.edu.argos.persistence.RelationalFixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;

import br.edu.argos.audit.persistence.entities.Auditoria;
import br.edu.argos.monitoring.persistence.entities.Evento;
import br.edu.argos.monitoring.persistence.entities.TipoClassificacaoEvento;
import br.edu.argos.monitoring.persistence.entities.TipoOrigemEvento;
import br.edu.argos.persistence.report.ReportGenerationReservations;
import br.edu.argos.persistence.report.ReportGenerationReservations.Granted;
import br.edu.argos.support.ApiHttpTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.metamodel.EntityType;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.modulith.events.core.PublicationTargetIdentifier;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Testcontainers
class PostgreSQLMigrationIntegrationTest {

  @Container
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.6-alpine");

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    registry.add(ApiHttpTest.EPHEMERAL_SECRETS_PROPERTY, () -> "true");
    registry.add(ApiHttpTest.EVENT_CONSUMER_STARTUP_PROPERTY, () -> "false");
    // Sem profile, KEYCLOAK_ISSUER_URI é obrigatória (SPEC-007, revisão 1.1.0). O emissor nunca é
    // consultado aqui: a descoberta só acontece quando chega um token.
    registry.add(
        "spring.security.oauth2.resourceserver.jwt.issuer-uri",
        () -> "http://127.0.0.1:9/realms/argos-test");
  }

  @Autowired private JdbcTemplate jdbcTemplate;

  @Autowired private DataSource dataSource;

  @Autowired private Flyway flyway;

  @Autowired private EntityManager entityManager;

  @Autowired private EventPublicationRegistry registry;

  @Autowired private PlatformTransactionManager transactionManager;

  @Autowired private ReportGenerationReservations reservations;

  @Test
  void acquiresAReportThroughTheConfiguredTransactionManager() {
    var fixture = new RelationalFixtures(jdbcTemplate);
    var report = fixture.report(fixture.standaloneSession(), null, fixture.user(), "geral");
    var attempt = UUID.randomUUID();
    var acquisition = reservations.acquire(report, attempt, Duration.ofMinutes(1));
    assertThat(acquisition).isInstanceOf(Granted.class);
    assertThat(reservations.acquire(report, attempt, Duration.ofMinutes(2))).isEqualTo(acquisition);
  }

  @Test
  void appliesAllMigrationsToAnEmptyDatabaseAndValidatesTheHistory() {
    assertThat(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).isEqualTo(1);
    assertThat(
            jdbcTemplate.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank",
                String.class))
        .containsExactly("1", "2", "3", "4", "5", "6", "7");
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT metadata_value FROM application_metadata WHERE metadata_key = 'schema_version'",
                String.class))
        .isEqualTo("1");
    assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("7");
    flyway.validate();
  }

  @Test
  void upgradesAnExistingV1PreservingTheChecksumAndData() {
    jdbcTemplate.execute("CREATE DATABASE upgrade_v1");
    var upgradeDataSource = new PGSimpleDataSource();
    upgradeDataSource.setServerNames(new String[] {POSTGRES.getHost()});
    upgradeDataSource.setPortNumbers(new int[] {POSTGRES.getMappedPort(5432)});
    upgradeDataSource.setDatabaseName("upgrade_v1");
    upgradeDataSource.setUser(POSTGRES.getUsername());
    upgradeDataSource.setPassword(POSTGRES.getPassword());
    var upgradeJdbc = new JdbcTemplate(upgradeDataSource);
    Flyway initial = Flyway.configure().dataSource(upgradeDataSource).target("1").load();
    assertThat(initial.migrate().migrationsExecuted).isOne();
    Map<String, Object> v1History =
        upgradeJdbc.queryForMap("SELECT * FROM flyway_schema_history WHERE version = '1'");
    upgradeJdbc.update("INSERT INTO application_metadata VALUES ('v1_fixture', 'preservado')");

    Flyway upgraded = Flyway.configure().dataSource(upgradeDataSource).load();
    assertThat(upgraded.migrate().migrationsExecuted).isEqualTo(6);
    assertThat(upgraded.info().current().getVersion().getVersion()).isEqualTo("7");
    upgraded.validate();

    assertThat(upgradeJdbc.queryForMap("SELECT * FROM flyway_schema_history WHERE version = '1'"))
        .isEqualTo(v1History);
    assertThat(
            upgradeJdbc.queryForObject(
                "SELECT metadata_value FROM application_metadata WHERE metadata_key = 'v1_fixture'",
                String.class))
        .isEqualTo("preservado");
    assertThat(upgradeJdbc.queryForObject("SELECT count(*) FROM eventos", Integer.class)).isZero();
  }

  @Test
  void doesNotReapplyVersionedMigrationsToTheSameDatabase() {
    Flyway restartedFlyway = Flyway.configure().dataSource(dataSource).load();

    assertThat(restartedFlyway.migrate().migrationsExecuted).isZero();
    assertThat(
            jdbcTemplate.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank",
                String.class))
        .containsExactly("1", "2", "3", "4", "5", "6", "7");
  }

  @Test
  void createsExactlyTheExpectedTablesAndNativeEnumLabels() {
    assertThat(
            jdbcTemplate.queryForList(
                "SELECT tablename FROM pg_tables WHERE schemaname = 'public'", String.class))
        .containsExactlyInAnyOrder(
            "application_metadata",
            "flyway_schema_history",
            "usuarios",
            "computadores",
            "catalogo_itens_blacklist",
            "presets_blacklist",
            "itens_preset",
            "sessoes_avaliacao",
            "versoes_blacklist_sessao",
            "participacoes",
            "conexoes",
            "eventos",
            "evidencias",
            "avisos_evidencias",
            "relatorios",
            "reservas_geracao_relatorio",
            "auditoria",
            "event_publication");

    assertThat(
            jdbcTemplate.queryForList(
                """
        SELECT t.typname || ': ' || string_agg(e.enumlabel::text, ', ' ORDER BY e.enumsortorder)
        FROM pg_enum e JOIN pg_type t ON e.enumtypid = t.oid
        WHERE t.typnamespace = 'public'::regnamespace
        GROUP BY t.typname
        """,
                String.class))
        .containsExactlyInAnyOrder(
            "status_sessao_avaliacao: criada, em_andamento, finalizada",
            "tipo_encerramento_sessao: professor, horario_limite",
            "tipo_status_participacao: pendente, confirmado, rejeitado, encerrado",
            "tipo_status_conexao: online, offline, encerrada",
            "tipo_classificacao_evento: registro, alerta",
            "tipo_origem_evento: cliente, servidor",
            "status_evidencia: pendente, recebida, recebida_com_atraso, inconsistente, nao_recebida",
            "status_geracao_relatorio: pendente, processando, pronto, falhou",
            "tipo_relatorio: geral, individual",
            "tipo_autor_preset: sistema, professor",
            "categoria_item_blacklist: programa, site, extensao, sinal_geral",
            "tipo_item_livre: programa, dominio_url");
  }

  @Test
  void validatesAllJpaEntitiesAgainstTheFlywaySchema() {
    assertThat(entityManager.getMetamodel().getEntities())
        .extracting(EntityType::getName)
        .containsExactlyInAnyOrder(
            "Usuario",
            "Computador",
            "CatalogoItemBlacklist",
            "PresetBlacklist",
            "ItemPreset",
            "SessaoAvaliacao",
            "VersaoBlacklistSessao",
            "Participacao",
            "Conexao",
            "Evento",
            "Evidencia",
            "Relatorio",
            "Auditoria",
            "DefaultJpaEventPublication");
  }

  @Test
  @Transactional
  void persistsAndReloadsAssignedUuidEnumJsonTimestampAndAuditReferences() {
    var fixture = new RelationalFixtures(jdbcTemplate);
    UUID connection = fixture.standaloneConnection();
    UUID eventId = UUID.randomUUID();
    UUID user = fixture.user();
    UUID session = fixture.standaloneSession();
    UUID auditId = UUID.randomUUID();
    var instant = NOW.toInstant();
    String json = "{ \"tipo\": \"exemplo\", \"contagem\": 1 }";

    entityManager.persist(
        new Evento(
            eventId,
            connection,
            3L,
            TipoOrigemEvento.cliente,
            "evento_exemplo",
            TipoClassificacaoEvento.alerta,
            json,
            instant,
            instant,
            HASH,
            false));
    entityManager.persist(
        new Auditoria(auditId, user, session, "exemplo", "evento", eventId, json, instant));
    entityManager.flush();
    entityManager.clear();

    var event =
        entityManager
            .createQuery(
                """
        SELECT e.id, e.conexaoId, e.origem, e.classificacao, e.dadosEvento,
               e.ocorridoEm, e.assinatura, e.analisadoEm
        FROM Evento e WHERE e.id = :id
        """,
                Tuple.class)
            .setParameter("id", eventId)
            .getSingleResult();
    assertThat(event.toArray())
        .containsExactly(
            eventId,
            connection,
            TipoOrigemEvento.cliente,
            TipoClassificacaoEvento.alerta,
            json,
            instant,
            HASH,
            null);
    var audit =
        entityManager
            .createQuery(
                """
        SELECT a.usuarioId, a.sessaoId, a.entidadeId, a.detalhes, a.ocorridoEm
        FROM Auditoria a WHERE a.id = :id
        """,
                Tuple.class)
            .setParameter("id", auditId)
            .getSingleResult();
    assertThat(audit.toArray()).containsExactly(user, session, eventId, json, instant);
  }

  @Test
  void storesReadsAndCompletesAPublicationThroughTheModulithRegistry() {
    // The payload exceeds 255 characters and must remain complete in PostgreSQL.
    var event = new TestPublication(UUID.randomUUID(), "publicacao-de-teste".repeat(30));
    var listener = PublicationTargetIdentifier.of("test-listener");
    var tx = new TransactionTemplate(transactionManager);
    UUID id =
        tx.execute(
            status -> registry.store(event, Stream.of(listener)).iterator().next().getIdentifier());

    assertThat(registry.findIncompletePublications())
        .filteredOn(publication -> publication.getIdentifier().equals(id))
        .singleElement()
        .satisfies(publication -> assertThat(publication.getEvent()).isEqualTo(event));
    tx.executeWithoutResult(status -> registry.markCompleted(event, listener));

    assertThat(registry.findIncompletePublications())
        .noneMatch(publication -> publication.getIdentifier().equals(id));
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT status FROM event_publication WHERE id = ? AND completion_date IS NOT NULL",
                String.class,
                id))
        .isEqualTo("COMPLETED");
  }

  record TestPublication(UUID id, String payload) {}
}
