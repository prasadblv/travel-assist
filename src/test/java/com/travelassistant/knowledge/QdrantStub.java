package com.travelassistant.knowledge;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;

/**
 * A local stand-in for the Qdrant REST API, built on the JDK's HTTP server so no dependency is
 * needed. It records every request and answers the queued replies in order; once the queue is empty
 * it answers 200 with an empty object.
 */
final class QdrantStub implements AutoCloseable {

  /** One request the stub received. */
  record Recorded(String method, String pathAndQuery, Map<String, String> headers, String body) {}

  /** One reply to send. */
  record Reply(int status, String body) {}

  private final HttpServer server;
  private final List<Recorded> received = new ArrayList<>();
  private final ConcurrentLinkedQueue<Reply> replies = new ConcurrentLinkedQueue<>();

  QdrantStub() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", this::handle);
    server.setExecutor(Executors.newCachedThreadPool());
    server.start();
  }

  String url() {
    return "http://127.0.0.1:" + server.getAddress().getPort();
  }

  void reply(int status, String body) {
    replies.add(new Reply(status, body));
  }

  List<Recorded> received() {
    return received;
  }

  private void handle(HttpExchange exchange) throws IOException {
    Map<String, String> headers = new java.util.HashMap<>();
    exchange
        .getRequestHeaders()
        .forEach((name, values) -> headers.put(name.toLowerCase(Locale.ROOT), values.get(0)));
    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    String query = exchange.getRequestURI().getRawQuery();
    String path = exchange.getRequestURI().getPath() + (query == null ? "" : "?" + query);
    received.add(new Recorded(exchange.getRequestMethod(), path, headers, body));
    Reply next = replies.poll();
    Reply answer = next == null ? new Reply(200, "{}") : next;
    byte[] bytes = answer.body().getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(answer.status(), bytes.length);
    try (OutputStream out = exchange.getResponseBody()) {
      out.write(bytes);
    }
  }

  @Override
  public void close() {
    server.stop(0);
  }
}
