package com.travelassistant.embedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.TestSecrets;
import com.travelassistant.embedding.EmbeddingProperties.ProviderSettings;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Voyage AI embeddings adapter (change request 2, Part A; change request 3, Change 2). Voyage
 * names the output size with {@code output_dimension}, not {@code dimensions}, and takes the
 * retrieval {@code input_type}; the request tests pin both.
 */
class VoyageEmbeddingClientTest {

  private static final String KEY = TestSecrets.get("test.credentials.embedding-api-key");
  private static final String SECRET_TEXT = "Voyage-secret-text-abc Kyoto";

  private final JsonMapper mapper = JsonMapper.builder().build();
  private EmbeddingStubProvider stub;
  private VoyageEmbeddingClient client;

  @BeforeEach
  void setUp() throws IOException {
    stub = new EmbeddingStubProvider();
    client = client(Duration.ofSeconds(5));
  }

  @AfterEach
  void tearDown() {
    stub.close();
  }

  @Test
  void sendsTheModelInputAndOutputDimensionWithBearerKey() throws Exception {
    stub.respond(200, reply(new float[] {0.1f, 0.2f, 0.3f}));

    client.embed(List.of(SECRET_TEXT), EmbeddingInputType.DOCUMENT);

    EmbeddingStubProvider.RecordedRequest sent = stub.lastRequest();
    assertThat(sent.path()).isEqualTo("/v1/embeddings");
    assertThat(sent.header("authorization")).isEqualTo("Bearer " + KEY);
    JsonNode body = mapper.readTree(sent.body());
    assertThat(body.path("model").asString()).isEqualTo("voyage-4");
    assertThat(body.path("output_dimension").asInt()).isEqualTo(3);
    assertThat(body.has("dimensions")).isFalse();
    assertThat(body.path("input").path(0).asString()).isEqualTo(SECRET_TEXT);
  }

  @Test
  void aDocumentCallSendsInputTypeDocument() throws Exception {
    stub.respond(200, reply(new float[] {1, 2, 3}));

    client.embed(List.of(SECRET_TEXT), EmbeddingInputType.DOCUMENT);

    JsonNode body = mapper.readTree(stub.lastRequest().body());
    assertThat(body.path("input_type").asString()).isEqualTo("document");
  }

  @Test
  void aQueryCallSendsInputTypeQuery() throws Exception {
    stub.respond(200, reply(new float[] {1, 2, 3}));

    client.embed(List.of("where to eat in Kyoto"), EmbeddingInputType.QUERY);

    JsonNode body = mapper.readTree(stub.lastRequest().body());
    assertThat(body.path("input_type").asString()).isEqualTo("query");
  }

  @Test
  void parsesTheVectorsInInputOrder() {
    stub.respond(
        200,
        "{\"object\":\"list\",\"data\":["
            + "{\"object\":\"embedding\",\"embedding\":[0.5,0.25,0.125],\"index\":1},"
            + "{\"object\":\"embedding\",\"embedding\":[1,2,3],\"index\":0}],"
            + "\"model\":\"voyage-4\"}");

    List<float[]> vectors = client.embed(List.of("first", "second"), EmbeddingInputType.DOCUMENT);

    assertThat(vectors.get(0)).containsExactly(1f, 2f, 3f);
    assertThat(vectors.get(1)).containsExactly(0.5f, 0.25f, 0.125f);
  }

  @Test
  void aRateLimitIsEmbeddingUnavailable() {
    stub.respond(429, "{\"detail\":\"Rate limit exceeded\"}");

    assertRefused(EmbeddingErrorCode.EMBEDDING_UNAVAILABLE);
  }

  @Test
  void aBadRequestIsEmbeddingRejected() {
    stub.respond(400, "{\"detail\":\"Invalid model\"}");

    assertRefused(EmbeddingErrorCode.EMBEDDING_REJECTED);
  }

  @Test
  void aCallThatRunsPastTheTimeoutIsEmbeddingTimeout() {
    stub.delayEachAnswerBy(Duration.ofMillis(1500));
    stub.respond(200, reply(new float[] {1, 2, 3}));
    VoyageEmbeddingClient impatient = client(Duration.ofMillis(200));

    assertThatThrownBy(() -> impatient.embed(List.of("text"), EmbeddingInputType.DOCUMENT))
        .isInstanceOfSatisfying(
            EmbeddingException.class,
            failure -> assertThat(failure.code()).isEqualTo(EmbeddingErrorCode.EMBEDDING_TIMEOUT));
  }

  @Test
  void aVectorOfAnotherDimensionIsDimensionMismatch() {
    stub.respond(200, reply(new float[] {1, 2, 3, 4}));

    assertRefused(EmbeddingErrorCode.EMBEDDING_DIMENSION_MISMATCH);
  }

  @Test
  void anEmptyListMakesNoCall() {
    assertThat(client.embed(List.of(), EmbeddingInputType.QUERY)).isEmpty();
    assertThat(stub.lastRequest()).isNull();
  }

  @Test
  void itReportsItsProviderModelAndDimension() {
    assertThat(client.provider()).isEqualTo(EmbeddingProvider.VOYAGE);
    assertThat(client.model()).isEqualTo("voyage-4");
    assertThat(client.dimensions()).isEqualTo(3);
  }

  private VoyageEmbeddingClient client(Duration timeout) {
    ProviderSettings settings =
        new ProviderSettings(stub.baseUrl(), "voyage-4", 3, KEY, timeout, 100);
    return new VoyageEmbeddingClient(settings, mapper, new EmbeddingHttpTransport());
  }

  private void assertRefused(EmbeddingErrorCode expected) {
    assertThatThrownBy(() -> client.embed(List.of("text"), EmbeddingInputType.DOCUMENT))
        .isInstanceOfSatisfying(
            EmbeddingException.class, failure -> assertThat(failure.code()).isEqualTo(expected));
  }

  private static String reply(float[] values) {
    StringBuilder numbers = new StringBuilder();
    for (int i = 0; i < values.length; i++) {
      if (i > 0) {
        numbers.append(',');
      }
      numbers.append(values[i]);
    }
    return "{\"object\":\"list\",\"data\":[{\"object\":\"embedding\",\"embedding\":["
        + numbers
        + "],\"index\":0}],\"model\":\"voyage-4\"}";
  }
}
