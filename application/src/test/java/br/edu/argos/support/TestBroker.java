package br.edu.argos.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.lifecycle.Startable;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.MountableFile;

/**
 * RabbitMQ dos testes do lote de eventos (SPEC-015, seção 9, Q-12): a imagem do Compose do
 * argos-infra, a topologia de uma cópia byte a byte do {@code definitions.json} e um usuário da API
 * com as permissões do {@code provision.sh}, sem {@code configure}, para provar que a API não
 * declara nada (INF-I5). A senha do usuário é gerada a cada execução; nenhuma fica em arquivo.
 */
public final class TestBroker implements Startable {

  public static final String IMAGE = "rabbitmq:3.13.7-management-alpine";

  /** Cópia de {@code argos-infra/rabbitmq/definitions.json} (commit cf1fbe7). */
  public static final String DEFINITIONS = "rabbitmq/definitions.json";

  public static final String DEFINITIONS_SHA256 =
      "ebef767a162348726d7fe6ae13693be3e4eef4e10a136ca25f34bec84ff1966b";

  public static final String QUEUE = "api.eventos.processar";
  public static final String DLQ = "api.eventos.processar.dlq";

  private static final String API_USER = "argos-api-teste";
  private static final String CONTAINER_DEFINITIONS = "/tmp/argos-definitions.json";

  private final RabbitMQContainer container;
  private final String apiPassword = UUID.randomUUID().toString();
  private CachingConnectionFactory adminConnections;

  public TestBroker() {
    container =
        new RabbitMQContainer(IMAGE)
            .withCopyFileToContainer(
                MountableFile.forClasspathResource(DEFINITIONS), CONTAINER_DEFINITIONS);
  }

  public RabbitMQContainer container() {
    return container;
  }

  /** Sobe o broker, importa a topologia e cria o usuário da API, como o {@code provision.sh}. */
  @Override
  public void start() {
    container.start();
    exec("rabbitmqctl", "import_definitions", CONTAINER_DEFINITIONS);
    exec("rabbitmqctl", "add_user", API_USER, apiPassword);
    exec(
        "rabbitmqctl",
        "set_permissions",
        "-p",
        "/",
        API_USER,
        "^$",
        "^argos\\.api$",
        "^(api\\.eventos\\.processar|api\\.evidencias\\.recebidas|api\\.relatorios\\.concluidos)$");
    adminConnections = new CachingConnectionFactory(container.getHost(), container.getAmqpPort());
    adminConnections.setUsername(container.getAdminUsername());
    adminConnections.setPassword(container.getAdminPassword());
  }

  /** Conexão da API com o usuário de privilégio mínimo. */
  public void register(DynamicPropertyRegistry registry) {
    registry.add("spring.rabbitmq.host", container::getHost);
    registry.add("spring.rabbitmq.port", container::getAmqpPort);
    registry.add("spring.rabbitmq.username", () -> API_USER);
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
    container.getDockerClient().pauseContainerCmd(container.getContainerId()).exec();
  }

  public void unpause() {
    container.getDockerClient().unpauseContainerCmd(container.getContainerId()).exec();
  }

  @Override
  public void stop() {
    if (adminConnections != null) {
      adminConnections.destroy();
    }
    container.stop();
  }

  private void exec(String... command) {
    try {
      var result = container.execInContainer(command);
      assertThat(result.getExitCode()).as(command[0] + " " + command[1]).isZero();
    } catch (java.io.IOException exception) {
      throw new IllegalStateException(exception);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(exception);
    }
  }
}
