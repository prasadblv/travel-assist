package com.travelassistant.llm;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A local stand-in for a provider's HTTP API, built on the JDK's own server so the tests need no
 * extra dependency. It records the last request and answers with a configured status, body, and
 * delay. Tests point an adapter at its base URL.
 */
final class StubProvider implements AutoCloseable {

  /** What the stub received. */
  record RecordedRequest(String method, String path, Map<String, String> headers, String body) {

    String header(String name) {
      return headers.get(name.toLowerCase(java.util.Locale.ROOT));
    }
  }

  private final HttpServer server;
  private final AtomicReference<RecordedRequest> last = new AtomicReference<>();
  private volatile int status = 200;
  private volatile String responseBody = "{}";
  private volatile Duration delay = Duration.ZERO;

  StubProvider() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", this::handle);
    server.setExecutor(Executors.newCachedThreadPool());
    server.start();
  }

  /**
   * Returns the base URL of the stub.
   *
   * @return for example {@code http://127.0.0.1:41234}
   */
  String baseUrl() {
    return "http://127.0.0.1:" + server.getAddress().getPort();
  }

  /**
   * Sets the next answer.
   *
   * @param httpStatus the HTTP status to send
   * @param body the body to send
   */
  void respond(int httpStatus, String body) {
    this.status = httpStatus;
    this.responseBody = body;
  }

  /**
   * Makes every answer wait before it is sent.
   *
   * @param wait the delay
   */
  void delayEachAnswerBy(Duration wait) {
    this.delay = wait;
  }

  /**
   * Returns the last request received.
   *
   * @return the request, or null when none arrived
   */
  RecordedRequest lastRequest() {
    return last.get();
  }

  private void handle(com.sun.net.httpserver.HttpExchange exchange) throws IOException {
    Map<String, String> headers = new java.util.HashMap<>();
    exchange
        .getRequestHeaders()
        .forEach(
            (name, values) -> headers.put(name.toLowerCase(java.util.Locale.ROOT), values.get(0)));
    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    last.set(
        new RecordedRequest(
            exchange.getRequestMethod(), exchange.getRequestURI().getPath(), headers, body));
    pause();
    byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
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
