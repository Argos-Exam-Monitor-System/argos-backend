package br.edu.argos.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.lifecycle.Startable;
import org.testcontainers.rabbitmq.RabbitMQContainer;

/**
 * RabbitMQ dos testes do lote de eventos (SPEC-015, seção 9, Q-12): a imagem do Compose do
 * argos-infra, a topologia de uma cópia byte a byte do {@code definitions.json} e um usuário da API
 * com as permissões do {@code provision.sh}, sem {@code configure}, para provar que a API não
 * declara nada (INF-I5). A senha do usuário é gerada a cada execução; nenhuma fica em arquivo.
 *
 * <p>O contêiner é compartilhado pela JVM (SPEC-024, seção 7.9, P-05): sobe na primeira execução e
 * o Ryuk o remove no fim. Cada {@link #start()} cria um vhost novo com a topologia e o usuário da
 * API, e cada {@link #stop()} os apaga; assim cada execução da classe de teste começa com filas
 * vazias, sem pagar a subida do broker a cada execução. {@link #stopApp()} e {@link #pause()} agem
 * no broker inteiro: quem os usa desfaz em {@code finally}, e as classes da JVM rodam em sequência.
 */
public final class TestBroker implements Startable {

  public static final String IMAGE = "rabbitmq:3.13.7-management-alpine";

  /** Cópia de {@code argos-infra/rabbitmq/definitions.json} (commit cf1fbe7). */
  public static final String DEFINITIONS = "rabbitmq/definitions.json";

  public static final String DEFINITIONS_SHA256 =
      "ebef767a162348726d7fe6ae13693be3e4eef4e10a136ca25f34bec84ff1966b";

  public static final String QUEUE = "api.eventos.processar";
  public static final String DLQ = "api.eventos.processar.dlq";

  private static final Pattern DEFAULT_VHOST = Pattern.compile("\"vhost\"\\s*:\\s*\"/\"");

  private static RabbitMQContainer server;

  private final String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
  private final String vhost = "argos-" + suffix;
  private final String apiUser = "argos-api-teste-" + suffix;
  private final String apiPassword = UUID.randomUUID().toString();
  private CachingConnectionFactory adminConnections;

  public RabbitMQContainer container() {
    return server();
  }

  /**
   * Cria o vhost, importa nele a topologia e cria o usuário da API com as permissões do {@code
   * provision.sh}.
   */
  @Override
  public void start() {
    var shared = server();
    var definitions = "/tmp/argos-definitions-" + suffix + ".json";
    shared.copyFileToContainer(Transferable.of(definitionsFor(vhost)), definitions);
    exec("rabbitmqctl", "add_vhost", vhost);
    exec(
        "rabbitmqctl", "set_permissions", "-p", vhost, shared.getAdminUsername(), ".*", ".*", ".*");
    exec("rabbitmqctl", "import_definitions", definitions);
    exec("rabbitmqctl", "add_user", apiUser, apiPassword);
    exec(
        "rabbitmqctl",
        "set_permissions",
        "-p",
        vhost,
        apiUser,
        "^$",
        "^argos\\.api$",
        "^(api\\.eventos\\.processar|api\\.evidencias\\.recebidas|api\\.relatorios\\.concluidos)$");
    adminConnections = new CachingConnectionFactory(shared.getHost(), shared.getAmqpPort());
    adminConnections.setUsername(shared.getAdminUsername());
    adminConnections.setPassword(shared.getAdminPassword());
    adminConnections.setVirtualHost(vhost);
  }

  /** Conexão da API com o usuário de privilégio mínimo, no vhost desta execução. */
  public void register(DynamicPropertyRegistry registry) {
    registry.add("spring.rabbitmq.host", () -> server().getHost());
    registry.add("spring.rabbitmq.port", () -> server().getAmqpPort());
    registry.add("spring.rabbitmq.virtual-host", () -> vhost);
    registry.add("spring.rabbitmq.username", () -> apiUser);
    registry.add("spring.rabbitmq.password", () -> apiPassword);
  }

  /** Mensagens prontas na fila, lidas pelo administrador. */
  public long ready(String queue) {
    return admin().execute(channel -> (long) channel.queueDeclarePassive(queue).getMessageCount());
  }

  /** Retira da DLQ a mensagem com o {@code message_id} dado, se ela já estiver lá. */
  public Message takeFromDlq(String messageId) {
    return take(DLQ, messageId);
  }

  /**
   * Esvazia a fila e devolve a última mensagem com o {@code message_id} dado, ou {@code null}. As
   * demais mensagens lidas são descartadas.
   */
  public Message take(String queue, String messageId) {
    var template = admin();
    Message found = null;
    for (var message = template.receive(queue);
        message != null;
        message = template.receive(queue)) {
      if (messageId.equals(message.getMessageProperties().getMessageId())) {
        found = message;
      }
    }
    return found;
  }

  public RabbitTemplate admin() {
    return new RabbitTemplate(adminConnections);
  }

  /** {@code rabbitmqctl stop_app}: o broker para e fecha as conexões; o contêiner continua. */
  public void stopApp() {
    exec("rabbitmqctl", "stop_app");
  }

  public void startApp() {
    exec("rabbitmqctl", "start_app");
    exec("rabbitmq-diagnostics", "-q", "check_port_connectivity");
  }

  /** {@code docker pause}: as conexões continuam abertas, mas nada é confirmado (MQ-010). */
  public void pause() {
    var shared = server();
    shared.getDockerClient().pauseContainerCmd(shared.getContainerId()).exec();
  }

  public void unpause() {
    var shared = server();
    shared.getDockerClient().unpauseContainerCmd(shared.getContainerId()).exec();
  }

  /** Apaga o vhost (com filas e mensagens) e o usuário da API desta execução. */
  @Override
  public void stop() {
    if (adminConnections != null) {
      adminConnections.destroy();
      adminConnections = null;
    }
    exec("rabbitmqctl", "delete_vhost", vhost);
    exec("rabbitmqctl", "delete_user", apiUser);
  }

  private static synchronized RabbitMQContainer server() {
    if (server == null) {
      var container = new RabbitMQContainer(IMAGE);
      container.start();
      server = container;
    }
    return server;
  }

  /** A topologia do {@code definitions.json}, com o vhost padrão trocado pelo desta execução. */
  private static byte[] definitionsFor(String vhost) {
    try (var input = TestBroker.class.getClassLoader().getResourceAsStream(DEFINITIONS)) {
      if (input == null) {
        throw new IllegalStateException("Sem " + DEFINITIONS + " no classpath de teste.");
      }
      var json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
      var matcher = DEFAULT_VHOST.matcher(json);
      var replaced = matcher.replaceAll(Matcher.quoteReplacement("\"vhost\": \"" + vhost + "\""));
      if (replaced.equals(json)) {
        throw new IllegalStateException("Topologia sem vhost padrão em " + DEFINITIONS);
      }
      return replaced.getBytes(StandardCharsets.UTF_8);
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  private void exec(String... command) {
    try {
      var result = server().execInContainer(command);
      assertThat(result.getExitCode()).as(command[0] + " " + command[1]).isZero();
    } catch (java.io.IOException exception) {
      throw new IllegalStateException(exception);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(exception);
    }
  }
}
