package com.travelassistant.integration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A deterministic stand-in for the OpenAI embeddings endpoint (BR4.6, BR1.18). Each word adds
 * weight to one of 1,536 dimensions chosen by its hash, so a query shares a dimension with a chunk
 * that uses the same word. Setting {@link #failing} makes the next calls answer 500, to prove that
 * a failed embedding saves nothing. No real provider is called.
 */
final class KnowledgeEmbeddingStub implements AutoCloseable {

  static final int DIMENSIONS = 1536;

  final AtomicBoolean failing = new AtomicBoolean(false);
  private final HttpServer server;
  private final JsonMapper json = JsonMapper.builder().build();

  KnowledgeEmbeddingStub() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/v1/embeddings", this::handle);
    server.setExecutor(Executors.newCachedThreadPool());
    server.start();
  }

  String baseUrl() {
    return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
  }

  /** The vector of a text, as the stub computes it. */
  static float[] vectorOf(String text) {
    float[] vector = new float[DIMENSIONS];
    vector[0] = 0.001f;
    for (String word : text.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
      if (!word.isEmpty()) {
        vector[Math.floorMod(word.hashCode(), DIMENSIONS)] += 1f;
      }
    }
    return vector;
  }

  private void handle(HttpExchange exchange) throws IOException {
    byte[] answer;
    int status;
    if (failing.get()) {
      status = 500;
      answer = "{\"error\":\"stub is failing on purpose\"}".getBytes(StandardCharsets.UTF_8);
    } else {
      status = 200;
      answer = reply(exchange).getBytes(StandardCharsets.UTF_8);
    }
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, answer.length);
    try (OutputStream out = exchange.getResponseBody()) {
      out.write(answer);
    }
  }

  private String reply(HttpExchange exchange) throws IOException {
    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    JsonNode input = json.readTree(body).path("input");
    StringBuilder data = new StringBuilder();
    for (int i = 0; i < input.size(); i++) {
      if (i > 0) {
        data.append(',');
      }
      data.append("{\"index\":").append(i).append(",\"embedding\":[");
      float[] vector = vectorOf(input.get(i).asString());
      for (int d = 0; d < vector.length; d++) {
        if (d > 0) {
          data.append(',');
        }
        data.append(vector[d]);
      }
      data.append("]}");
    }
    return "{\"data\":[" + data + "]}";
  }

  @Override
  public void close() {
    server.stop(0);
  }
}
