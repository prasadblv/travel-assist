package com.travelassistant.embedding;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A local stand-in for an embeddings API, built on the JDK's own server so the tests need no extra
 * dependency. It records the last request and answers with a configured status, body, and delay. A
 * copy of the llm package's stub, kept separate so the two test packages stay independent.
 */
final class EmbeddingStubProvider implements AutoCloseable {

  /** What the stub received. */
  record RecordedRequest(String method, String path, Map<String, String> headers, String body) {

    String header(String name) {
      return headers.get(name.toLowerCase(Locale.ROOT));
    }
  }

  private final HttpServer server;
  private final AtomicReference<RecordedRequest> last = new AtomicReference<>();
  private final ConcurrentLinkedQueue<String> queued = new ConcurrentLinkedQueue<>();
  private volatile int status = 200;
  private volatile String responseBody = "{}";
  private volatile Duration delay = Duration.ZERO;

  EmbeddingStubProvider() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", this::handle);
    server.setExecutor(Executors.newCachedThreadPool());
    server.start();
  }

  String baseUrl() {
    return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
  }

  void respond(int httpStatus, String body) {
    this.status = httpStatus;
    this.responseBody = body;
  }

  void delayEachAnswerBy(Duration wait) {
    this.delay = wait;
  }

  /**
   * Queues a reply for the next call; queued replies are used in order before the fixed answer.
   *
   * @param body the body to send for one call
   */
  void queueReply(String body) {
    queued.add(body);
  }

  RecordedRequest lastRequest() {
    return last.get();
  }

  private void handle(HttpExchange exchange) throws IOException {
    Map<String, String> headers = new HashMap<>();
    exchange
        .getRequestHeaders()
        .forEach((name, values) -> headers.put(name.toLowerCase(Locale.ROOT), values.get(0)));
    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    last.set(
        new RecordedRequest(
            exchange.getRequestMethod(), exchange.getRequestURI().getPath(), headers, body));
    pause();
    String answer = queued.poll();
    byte[] bytes = (answer != null ? answer : responseBody).getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, bytes.length);
    try (OutputStream out = exchange.getResponseBody()) {
      out.write(bytes);
    }
  }

  private void pause() {
    try {
      Thread.sleep(delay.toMillis());
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public void close() {
    server.stop(0);
  }
}
