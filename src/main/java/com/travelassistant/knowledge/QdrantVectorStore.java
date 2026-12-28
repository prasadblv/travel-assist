package com.travelassistant.knowledge;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Qdrant adapter over its REST API (version 1.15.x; FR3.2, C11). It uses the JDK HTTP client, so no
 * client dependency is added; the same choice was made for the LLM and embedding layers. Failures
 * become {@link VectorStoreException} with a message that carries no key, text, or query.
 */
@Component
public class QdrantVectorStore implements KnowledgeVectorStore {

  /** Points sent per write request. */
  static final int WRITE_BATCH = 100;

  /** Payload field names. Filters and the keyword index use the same names. */
  static final String FIELD_DOCUMENT = "documentId";

  static final String FIELD_REVISION = "revisionId";
  static final String FIELD_CHUNK = "chunkIndex";
  static final String FIELD_TEXT = "text";

  private final URI base;
  private final String apiKey;
  private final Duration timeout;
  private final JsonMapper mapper;
  private final HttpClient http;

  /**
   * Creates the adapter from the knowledge settings.
   *
   * @param properties the knowledge settings (Qdrant URL, key, timeout)
   * @param mapper the JSON mapper
   */
  @Autowired
  public QdrantVectorStore(KnowledgeProperties properties, JsonMapper mapper) {
    this(
        properties.qdrant().url(),
        properties.qdrant().apiKey(),
        properties.qdrant().timeout(),
        mapper);
  }

  /**
   * Creates the adapter from explicit values. Used by tests that point at a stub.
   *
   * @param url base URL of the Qdrant REST API
   * @param apiKey optional API key, or null or blank for none
   * @param timeout time allowed for one request
   * @param mapper the JSON mapper
   */
  QdrantVectorStore(String url, String apiKey, Duration timeout, JsonMapper mapper) {
    String trimmed = url;
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    this.base = URI.create(trimmed);
    this.apiKey = apiKey;
    this.timeout = timeout;
    this.mapper = mapper;
    this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
  }

  @Override
  public Optional<Integer> storedDimension(String collection) {
    HttpResponse<String> reply = send("GET", "/collections/" + collection, null, "read collection");
    if (reply.statusCode() == 404) {
      return Optional.empty();
    }
    requireSuccess(reply, "read collection");
    JsonNode size =
        parse(reply.body(), "read collection")
            .path("result")
            .path("config")
            .path("params")
            .path("vectors")
            .path("size");
    if (!size.isNumber()) {
      throw new VectorStoreException("Qdrant returned a collection description without a size.");
    }
    return Optional.of(size.asInt());
  }

  @Override
  public void createCollection(String collection, int dimensions) {
    ObjectNode body = mapper.createObjectNode();
    ObjectNode vectors = body.putObject("vectors");
    vectors.put("size", dimensions);
    vectors.put("distance", "Cosine");
    requireSuccess(
        send("PUT", "/collections/" + collection, json(body), "create collection"),
        "create collection");

    ObjectNode index = mapper.createObjectNode();
    index.put("field_name", FIELD_DOCUMENT);
    index.put("field_schema", "keyword");
    requireSuccess(
        send("PUT", "/collections/" + collection + "/index", json(index), "index documentId"),
        "index documentId");
  }

  @Override
  public void upsert(String collection, List<ChunkVector> chunks) {
    for (int from = 0; from < chunks.size(); from += WRITE_BATCH) {
      List<ChunkVector> batch = chunks.subList(from, Math.min(from + WRITE_BATCH, chunks.size()));
      ObjectNode body = mapper.createObjectNode();
      ArrayNode points = body.putArray("points");
      for (ChunkVector chunk : batch) {
        points.add(point(chunk));
      }
      requireSuccess(
          send("PUT", "/collections/" + collection + "/points?wait=true", json(body), "write"),
          "write");
    }
  }

  @Override
  public List<VectorHit> search(String collection, float[] query, int limit) {
    ObjectNode body = mapper.createObjectNode();
    ArrayNode vector = body.putArray("query");
    for (float value : query) {
      vector.add(value);
    }
    body.put("limit", limit);
    body.put("with_payload", true);
    HttpResponse<String> reply =
        send("POST", "/collections/" + collection + "/points/query", json(body), "search");
    requireSuccess(reply, "search");
    return hits(parse(reply.body(), "search"));
  }

  @Override
  public void deleteDocument(String collection, String documentId) {
    ObjectNode body = mapper.createObjectNode();
    body.putObject("filter").putArray("must").add(match(FIELD_DOCUMENT, documentId));
    requireSuccess(deletePoints(collection, body), "delete document");
  }

  @Override
  public void deleteOtherRevisions(String collection, String documentId, String keptRevisionId) {
    ObjectNode body = mapper.createObjectNode();
    ObjectNode filter = body.putObject("filter");
    filter.putArray("must").add(match(FIELD_DOCUMENT, documentId));
    filter.putArray("must_not").add(match(FIELD_REVISION, keptRevisionId));
    requireSuccess(deletePoints(collection, body), "delete old revision");
  }

  @Override
  public void deleteRevision(String collection, String documentId, String revisionId) {
    ObjectNode body = mapper.createObjectNode();
    ObjectNode filter = body.putObject("filter");
    ArrayNode must = filter.putArray("must");
    must.add(match(FIELD_DOCUMENT, documentId));
    must.add(match(FIELD_REVISION, revisionId));
    requireSuccess(deletePoints(collection, body), "delete staged revision");
  }

  private HttpResponse<String> deletePoints(String collection, ObjectNode body) {
    return send(
        "POST", "/collections/" + collection + "/points/delete?wait=true", json(body), "delete");
  }

  private ObjectNode point(ChunkVector chunk) {
    ObjectNode point = mapper.createObjectNode();
    point.put("id", UUID.randomUUID().toString());
    ArrayNode vector = point.putArray("vector");
    for (float value : chunk.vector()) {
      vector.add(value);
    }
    ObjectNode payload = point.putObject("payload");
    payload.put(FIELD_DOCUMENT, chunk.documentId());
    payload.put(FIELD_REVISION, chunk.revisionId());
    payload.put(FIELD_CHUNK, chunk.chunkIndex());
    payload.put(FIELD_TEXT, chunk.text());
    return point;
  }

  private ObjectNode match(String key, String value) {
    ObjectNode condition = mapper.createObjectNode();
    condition.put("key", key);
    condition.putObject("match").put("value", value);
    return condition;
  }

  private List<VectorHit> hits(JsonNode root) {
    JsonNode result = root.path("result");
    JsonNode points = result.isObject() ? result.path("points") : result;
    if (!points.isArray()) {
      throw new VectorStoreException("Qdrant returned a search reply without points.");
    }
    List<VectorHit> hits = new ArrayList<>(points.size());
    for (JsonNode point : points) {
      JsonNode payload = point.path("payload");
      hits.add(
          new VectorHit(
              payload.path(FIELD_DOCUMENT).asString(""),
              payload.path(FIELD_REVISION).asString(""),
              payload.path(FIELD_TEXT).asString(""),
              (float) point.path("score").asDouble(0.0)));
    }
    return hits;
  }

  private HttpResponse<String> send(String method, String path, String body, String operation) {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(base.resolve(path))
            .timeout(timeout)
            .header("Content-Type", "application/json")
            .method(
                method,
                body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(body));
    if (apiKey != null && !apiKey.isBlank()) {
      request.header("api-key", apiKey);
    }
    try {
      return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    } catch (IOException unreachable) {
      throw new VectorStoreException(
          "Could not reach Qdrant to " + operation + " (timeout or connection failure).",
          unreachable);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new VectorStoreException("Interrupted while calling Qdrant to " + operation + ".");
    }
  }

  private static void requireSuccess(HttpResponse<String> reply, String operation) {
    if (reply.statusCode() < 200 || reply.statusCode() >= 300) {
      throw new VectorStoreException(
          "Qdrant answered HTTP " + reply.statusCode() + " to " + operation + ".");
    }
  }

  private JsonNode parse(String body, String operation) {
    try {
      return mapper.readTree(body);
    } catch (RuntimeException malformed) {
      throw new VectorStoreException("Qdrant sent an unreadable reply to " + operation + ".");
    }
  }

  private String json(JsonNode body) {
    return mapper.writeValueAsString(body);
  }
}
