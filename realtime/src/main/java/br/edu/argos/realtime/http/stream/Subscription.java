package br.edu.argos.realtime.http.stream;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Uma inscrição no stream de uma sessão (SPEC-018, seção 7.4, Q-05): fila limitada, drenada em
 * ordem por uma thread virtual. Fila cheia ou envio com erro encerram a inscrição; a dashboard
 * reabre o stream e recarrega pelas rotas de consulta (Q-03).
 */
final class Subscription {

  private static final Logger LOG = LoggerFactory.getLogger(Subscription.class);

  private final UUID id = UUID.randomUUID();
  private final UUID sessionId;
  private final SseEmitter emitter;
  private final BlockingQueue<Frame> queue;
  private final Consumer<Subscription> onClose;
  private final AtomicBoolean closed = new AtomicBoolean();
  private final Thread worker;

  Subscription(UUID sessionId, SseEmitter emitter, int capacity, Consumer<Subscription> onClose) {
    this.sessionId = sessionId;
    this.emitter = emitter;
    this.queue = new ArrayBlockingQueue<>(capacity);
    this.onClose = onClose;
    emitter.onCompletion(() -> close(false));
    emitter.onTimeout(() -> close(true));
    emitter.onError(error -> close(false));
    this.worker = Thread.ofVirtual().name("sse-" + id).unstarted(this::drain);
  }

  UUID sessionId() {
    return sessionId;
  }

  void start() {
    worker.start();
  }

  /** Enfileira sem esperar. Fila cheia encerra a inscrição. */
  void offer(Frame frame) {
    if (closed.get()) {
      return;
    }
    if (!queue.offer(frame)) {
      LOG.warn("Stream {} da sessão {} encerrado: fila cheia.", id, sessionId);
      close(true);
    }
  }

  /** Encerra a inscrição; {@code complete} termina a resposta HTTP. */
  void close(boolean complete) {
    if (!closed.compareAndSet(false, true)) {
      return;
    }
    worker.interrupt();
    onClose.accept(this);
    if (complete) {
      emitter.complete();
    }
  }

  private void drain() {
    try {
      while (!closed.get()) {
        var frame = queue.take();
        emitter.send(frame.toEvent());
      }
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    } catch (IOException | IllegalStateException failure) {
      // Cliente foi embora ou a resposta já terminou: o contêiner avisa pelo onError.
      LOG.debug("Stream {} da sessão {} encerrado no envio.", id, sessionId);
      close(false);
    }
  }

  /** Uma mensagem ({@code event:}, {@code id:} e {@code data:}) ou um comentário. */
  record Frame(String name, String id, String data, String comment) {

    static Frame message(String name, String id, String data) {
      return new Frame(name, id, data, null);
    }

    static Frame comment(String text) {
      return new Frame(null, null, null, text);
    }

    SseEmitter.SseEventBuilder toEvent() {
      if (comment != null) {
        return SseEmitter.event().comment(comment);
      }
      return SseEmitter.event().name(name).id(id).data(data);
    }
  }
}
