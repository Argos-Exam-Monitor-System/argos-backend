package br.edu.argos.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers
class PostgreSQLMigrationIntegrationTest {

  @Container
  static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16.6-alpine");

  @DynamicPropertySource
  static void configureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
  }

  @Autowired private JdbcTemplate jdbcTemplate;

  @Autowired private DataSource dataSource;

  @Autowired private Flyway flyway;

  @Test
  void connectsToPostgreSQLAndExecutesTheInitialMigration() {
    Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
    Integer migrations =
        jdbcTemplate.queryForObject(
            """
            SELECT COUNT(*)
            FROM flyway_schema_history
            WHERE version = '1'
              AND success = TRUE
            """,
            Integer.class);
    String schemaVersion =
        jdbcTemplate.queryForObject(
            "SELECT metadata_value FROM application_metadata WHERE metadata_key = 'schema_version'",
            String.class);

    assertThat(result).isEqualTo(1);
    assertThat(migrations).isEqualTo(1);
    assertThat(schemaVersion).isEqualTo("1");
    assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("1");
  }

  @Test
  void doesNotReapplyVersionedMigrationsToTheSameDatabase() {
    Flyway restartedFlyway = Flyway.configure().dataSource(dataSource).load();

    assertThat(restartedFlyway.migrate().migrationsExecuted).isZero();
    assertThat(
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = TRUE",
                Integer.class))
        .isEqualTo(1);
  }
}
