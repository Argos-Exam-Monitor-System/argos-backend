package br.edu.argos.support;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente SSE de teste (SPEC-018): abre {@code GET /sessions/{id}/stream} com o Bearer no header,
 * como a dashboard com {@code fetch} (API-R-01), e guarda cada mensagem e comentário com o instante
 * de chegada, para os casos e para a medição de latência (NFR-09).
 */
public final class SseStream implements AutoCloseable {

  private static final HttpClient CLIENT =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final HttpResponse<InputStream> response;
  private final List<Message> messages = new CopyOnWriteArrayList<>();
  private final List<String> comments = new CopyOnWriteArrayList<>();
  private final Thread reader;
  private volatile boolean ended;

  private SseStream(HttpResponse<InputStream> response) {
    this.response = response;
    this.reader = Thread.ofVirtual().start(this::read);
  }

  /** Abre o stream; a resposta pode ser um erro, com o corpo em {@link #errorBody()}. */
  public static SseStream open(int port, String sessionId, String token) throws Exception {
    return open(
        URI.create("http://127.0.0.1:" + port + "/api/v1/sessions/" + sessionId + "/stream"),
        token);
  }

  public static SseStream open(URI uri, String token) throws Exception {
    var builder = HttpRequest.newBuilder(uri).header("Accept", "text/event-stream").GET();
    if (token != null) {
      builder.header("Authorization", "Bearer " + token);
    }
    return new SseStream(CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream()));
  }

  public int statusCode() {
    return response.statusCode();
  }

  public Map<String, List<String>> headers() {
    return response.headers().map();
  }

  public String header(String name) {
    return response.headers().firstValue(name).orElse("");
  }

  /** Corpo de uma resposta de erro (não é stream). */
  public String errorBody() throws InterruptedException {
    reader.join(Duration.ofSeconds(5));
    return String.join("\n", comments);
  }

  public List<Message> messages() {
    return List.copyOf(messages);
  }

  public List<Message> messages(String event) {
    return messages.stream().filter(message -> message.event().equals(event)).toList();
  }

  public List<String> comments() {
    return List.copyOf(comments);
  }

  /** O servidor terminou a resposta. */
  public boolean ended() {
    return ended;
  }

  /** Primeira mensagem do tipo que satisfaz a condição, esperando até {@code timeout}. */
  public Message await(String event, Predicate<JsonNode> condition, Duration timeout)
      throws InterruptedException {
    var deadline = System.nanoTime() + timeout.toNanos();
    while (System.nanoTime() < deadline) {
      for (var message : messages) {
        if (message.event().equals(event) && condition.test(message.data())) {
          return message;
        }
      }
      Thread.sleep(20);
    }
    throw new AssertionError(
        "Mensagem " + event + " não chegou em " + timeout + ". Recebidas: " + messages);
  }

  public Message await(String event, Predicate<JsonNode> condition) throws InterruptedException {
    return await(event, condition, Duration.ofSeconds(10));
  }

  /** Mensagens do tipo que satisfazem a condição. */
  public List<Message> matching(String event, Predicate<JsonNode> condition) {
    return messages.stream()
        .filter(message -> message.event().equals(event) && condition.test(message.data()))
        .toList();
  }

  @Override
  public void close() {
    reader.interrupt();
    try {
      response.body().close();
    } catch (IOException ignored) {
      // O stream já pode ter terminado.
    }
  }

  private void read() {
    var streaming = header("Content-Type").startsWith("text/event-stream");
    try (var lines =
        new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
      if (!streaming) {
        comments.add(new String(response.body().readAllBytes(), StandardCharsets.UTF_8));
        return;
      }
      String event = null;
      String id = null;
      var data = new ArrayList<String>();
      String line;
      while ((line = lines.readLine()) != null) {
        if (line.isEmpty()) {
          if (event != null) {
            messages.add(
                new Message(event, id, JSON.readTree(String.join("\n", data)), System.nanoTime()));
          }
          event = null;
          id = null;
          data.clear();
        } else if (line.startsWith(":")) {
          comments.add(line);
        } else if (line.startsWith("event:")) {
          event = line.substring("event:".length()).trim();
        } else if (line.startsWith("id:")) {
          id = line.substring("id:".length()).trim();
        } else if (line.startsWith("data:")) {
          data.add(line.substring("data:".length()));
        }
      }
    } catch (IOException exception) {
      // Fechado pelo teste ou pelo servidor.
    } finally {
      ended = true;
    }
  }

  /**
   * Uma mensagem recebida.
   *
   * @param receivedAtNanos {@link System#nanoTime()} na chegada
   */
  public record Message(String event, String id, JsonNode data, long receivedAtNanos) {}
}
