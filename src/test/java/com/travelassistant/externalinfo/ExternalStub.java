package com.travelassistant.externalinfo;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * A local stand-in for the online sources, built on the JDK's own HTTP server so the tests need no
 * extra dependency and call no real provider. Each path has one fixed answer, which can be slowed
 * down to test timeouts. Every request is recorded for assertions.
 */
final class ExternalStub implements AutoCloseable {

  /** What the stub received. */
  record Recorded(
      String method, String path, String query, Map<String, String> headers, String body) {

    /**
     * Reads one request header, case-insensitively.
     *
     * @param name the header name
     * @return the value, or null when absent
     */
    String header(String name) {
      return headers.get(name.toLowerCase(Locale.ROOT));
    }
  }

  private record Answer(int status, String body, Duration delay) {}

  private final HttpServer server;
  private final Map<String, Answer> answers = new HashMap<>();
  private final List<Recorded> received = new CopyOnWriteArrayList<>();
  private boolean closed;

  ExternalStub() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", this::handle);
    server.setExecutor(Executors.newCachedThreadPool());
    server.start();
  }

  /**
   * Returns the address of the stub with a path prefix.
   *
   * @param prefix the path prefix, for example {@code /v1}; may be empty
   * @return the base URL
   */
  String baseUrl(String prefix) {
    return "http://127.0.0.1:" + server.getAddress().getPort() + prefix;
  }

  /**
   * Sets the fixed answer for one path.
   *
   * @param path the request path, including any prefix
   * @param status the HTTP status to send
   * @param body the body to send
   */
  synchronized void answer(String path, int status, String body) {
    answers.put(path, new Answer(status, body, Duration.ZERO));
  }

  /**
   * Sets a slow answer for one path, so a client with a shorter timeout gives up.
   *
   * @param path the request path
   * @param delay how long to wait before answering
   * @param body the body to send after the delay
   */
  synchronized void answerAfter(String path, Duration delay, String body) {
    answers.put(path, new Answer(200, body, delay));
  }

  /**
   * Returns every request received so far, in order.
   *
   * @return the requests
   */
  List<Recorded> received() {
    return List.copyOf(received);
  }

  /**
   * Returns the most recent request to a path.
   *
   * @param path the request path
   * @return the request
   * @throws IllegalStateException when no request reached that path
   */
  Recorded lastFor(String path) {
    for (int i = received.size() - 1; i >= 0; i--) {
      if (received.get(i).path().equals(path)) {
        return received.get(i);
      }
    }
    throw new IllegalStateException("No request reached " + path);
  }

  private void handle(HttpExchange exchange) throws IOException {
    Map<String, String> headers = new HashMap<>();
    exchange
        .getRequestHeaders()
        .forEach((name, values) -> headers.put(name.toLowerCase(Locale.ROOT), values.get(0)));
    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    String path = exchange.getRequestURI().getPath();
    received.add(
        new Recorded(
            exchange.getRequestMethod(),
            path,
            exchange.getRequestURI().getRawQuery(),
            headers,
            body));
    Answer answer;
    synchronized (this) {
      answer = answers.getOrDefault(path, new Answer(404, "{}", Duration.ZERO));
    }
    pause(answer.delay());
    byte[] bytes = answer.body().getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(answer.status(), bytes.length);
    try (OutputStream out = exchange.getResponseBody()) {
      out.write(bytes);
    }
  }

  private static void pause(Duration delay) {
    try {
      Thread.sleep(delay.toMillis());
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public synchronized void close() {
    if (!closed) {
      closed = true;
      server.stop(0);
    }
  }
}
