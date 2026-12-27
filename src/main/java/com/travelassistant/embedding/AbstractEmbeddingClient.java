package com.travelassistant.embedding;

import com.travelassistant.embedding.EmbeddingProperties.ProviderSettings;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Batching, reply parsing, and dimension checks shared by the embedding adapters. Both supported
 * providers take {@code input} and {@code model} in a POST, answer with {@code data[].embedding}
 * and {@code data[].index}, and authenticate with a Bearer key. They differ only in the field that
 * names the output dimension, which {@link #dimensionField()} supplies.
 */
abstract class AbstractEmbeddingClient implements EmbeddingClient {

  private static final String ENDPOINT_PATH = "/embeddings";
  private static final int MAX_BATCH = 1000;

  private final EmbeddingProvider provider;
  private final String model;
  private final int dimensions;
  private final URI endpoint;
  private final String apiKey;
  private final Duration timeout;
  private final int batchSize;
  private final JsonMapper mapper;
  private final EmbeddingHttpTransport transport;

  /**
   * Creates the client from validated settings.
   *
   * @param provider the provider this client calls
   * @param settings the validated settings (base URL, model, dimension, key, timeout, batch size)
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   */
  AbstractEmbeddingClient(
      EmbeddingProvider provider,
      ProviderSettings settings,
      JsonMapper mapper,
      EmbeddingHttpTransport transport) {
    this.provider = provider;
    this.model = settings.model();
    this.dimensions = settings.dimensions();
    this.endpoint = joinEndpoint(settings.baseUrl());
    this.apiKey = settings.apiKey();
    this.timeout = settings.timeout();
    this.batchSize = Math.min(settings.batchSize(), MAX_BATCH);
    this.mapper = mapper;
    this.transport = transport;
  }

  /**
   * Names the request field that sets the output dimension.
   *
   * @return {@code dimensions} for OpenAI, {@code output_dimension} for Voyage
   */
  protected abstract String dimensionField();

  /**
   * Adds the provider's input-type field to the request body, when the provider takes one. The
   * default adds nothing: the OpenAI embeddings endpoint has no input type, so its body carries no
   * such field (change request 3, Change 2).
   *
   * @param root the request body being built
   * @param inputType the input type named by the caller
   */
  protected void addInputType(ObjectNode root, EmbeddingInputType inputType) {}

  @Override
  public List<float[]> embed(List<String> texts, EmbeddingInputType inputType) {
    if (inputType == null) {
      throw new IllegalArgumentException("Every embedding call must name DOCUMENT or QUERY.");
    }
    for (String text : texts) {
      if (text == null || text.isBlank()) {
        throw new IllegalArgumentException("Every text to embed must be non-blank.");
      }
    }
    List<float[]> vectors = new ArrayList<>(texts.size());
    for (int from = 0; from < texts.size(); from += batchSize) {
      List<String> batch = texts.subList(from, Math.min(from + batchSize, texts.size()));
      String reply =
          transport.post(
              provider,
              model,
              batch.size(),
              endpoint,
              Map.of("Authorization", "Bearer " + apiKey),
              requestBody(batch, inputType),
              timeout);
      vectors.addAll(parseVectors(reply, batch.size()));
    }
    return vectors;
  }

  @Override
  public EmbeddingProvider provider() {
    return provider;
  }

  @Override
  public String model() {
    return model;
  }

  @Override
  public int dimensions() {
    return dimensions;
  }

  private String requestBody(List<String> batch, EmbeddingInputType inputType) {
    ObjectNode root = mapper.createObjectNode();
    ArrayNode input = root.putArray("input");
    batch.forEach(input::add);
    root.put("model", model);
    root.put(dimensionField(), dimensions);
    addInputType(root, inputType);
    return mapper.writeValueAsString(root);
  }

  /**
   * Reads the vectors of one reply, in input order, and checks each against the configured
   * dimension.
   *
   * @param reply the reply body
   * @param expected the number of texts sent
   * @return one vector per text
   * @throws EmbeddingException EMBEDDING_UNAVAILABLE for a malformed reply, or
   *     EMBEDDING_DIMENSION_MISMATCH for a vector of another length
   */
  private List<float[]> parseVectors(String reply, int expected) {
    JsonNode root = parse(reply);
    JsonNode data = root.path("data");
    if (!data.isArray() || data.size() != expected) {
      throw unavailable("sent a reply with the wrong number of vectors.");
    }
    float[][] ordered = new float[expected][];
    for (JsonNode item : data) {
      int index = item.path("index").asInt(-1);
      JsonNode values = item.path("embedding");
      if (index < 0 || index >= expected || ordered[index] != null || !values.isArray()) {
        throw unavailable("sent a reply with a malformed embedding entry.");
      }
      ordered[index] = toVector(values);
    }
    List<float[]> result = new ArrayList<>(expected);
    for (float[] vector : ordered) {
      if (vector == null) {
        throw unavailable("sent a reply that is missing an embedding.");
      }
      result.add(vector);
    }
    return result;
  }

  private float[] toVector(JsonNode values) {
    if (values.size() != dimensions) {
      throw new EmbeddingException(
          EmbeddingErrorCode.EMBEDDING_DIMENSION_MISMATCH,
          provider.setting()
              + " returned vectors of "
              + values.size()
              + " values, but the configured dimension is "
              + dimensions
              + ". Check app.embedding settings and rebuild any collection.");
    }
    float[] vector = new float[values.size()];
    for (int i = 0; i < vector.length; i++) {
      vector[i] = (float) values.get(i).asDouble();
    }
    return vector;
  }

  private JsonNode parse(String reply) {
    try {
      return mapper.readTree(reply);
    } catch (JacksonException malformed) {
      throw unavailable("sent a reply that is not JSON.");
    }
  }

  private EmbeddingException unavailable(String detail) {
    return new EmbeddingException(
        EmbeddingErrorCode.EMBEDDING_UNAVAILABLE, provider.setting() + " " + detail);
  }

  private static URI joinEndpoint(String baseUrl) {
    String trimmed = baseUrl;
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return URI.create(trimmed + ENDPOINT_PATH);
  }
}
