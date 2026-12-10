package br.edu.argos.support;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import org.testcontainers.lifecycle.Startable;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL dos testes de integração, compartilhado pela JVM (SPEC-024, seção 7.9, P-05). Um único
 * contêiner sobe na primeira execução e fica até o fim da JVM, quando o Ryuk o remove. Cada {@link
 * #start()} cria um banco novo e vazio, e cada {@link #stop()} o apaga: com {@code @Container}
 * estático, cada execução da classe de teste começa com banco limpo, como quando cada classe subia
 * o próprio contêiner, mas sem pagar a subida a cada execução. Isso pesa no teste de mutação, que
 * reexecuta a mesma classe para cada mutante.
 */
public final class TestDatabase implements Startable {

  public static final String IMAGE = "postgres:16.6-alpine";

  private static PostgreSQLContainer server;

  private String name;

  @Override
  public void start() {
    var shared = server();
    name = "argos_" + UUID.randomUUID().toString().replace("-", "");
    execute(shared, "CREATE DATABASE " + name);
  }

  @Override
  public void stop() {
    if (name != null) {
      execute(server(), "DROP DATABASE IF EXISTS " + name + " WITH (FORCE)");
      name = null;
    }
  }

  public String getJdbcUrl() {
    if (name == null) {
      throw new IllegalStateException("Banco de teste ainda não criado: falta o start().");
    }
    var shared = server();
    return "jdbc:postgresql://"
        + shared.getHost()
        + ":"
        + shared.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT)
        + "/"
        + name;
  }

  public String getUsername() {
    return server().getUsername();
  }

  public String getPassword() {
    return server().getPassword();
  }

  private static synchronized PostgreSQLContainer server() {
    if (server == null) {
      var container = new PostgreSQLContainer(IMAGE);
      container.start();
      server = container;
    }
    return server;
  }

  /** {@code CREATE}/{@code DROP DATABASE} não rodam em transação; a conexão fica em autocommit. */
  private static void execute(PostgreSQLContainer shared, String statement) {
    try (var connection =
            DriverManager.getConnection(
                shared.getJdbcUrl(), shared.getUsername(), shared.getPassword());
        var sql = connection.createStatement()) {
      sql.execute(statement);
    } catch (SQLException failure) {
      throw new IllegalStateException("Falha no banco de teste: " + statement, failure);
    }
  }
}
