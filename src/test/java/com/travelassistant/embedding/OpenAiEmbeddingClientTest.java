package com.travelassistant.embedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.travelassistant.TestSecrets;
import com.travelassistant.embedding.EmbeddingProperties.ProviderSettings;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The OpenAI embeddings adapter (change request 2, Part A). Dimension 3 keeps the stub replies
 * small; the factory tests cover the real 1,536 setting. The log test proves the key and the text
 * never reach a log line (BR1.16).
 */
class OpenAiEmbeddingClientTest {

  private static final String KEY = TestSecrets.get("test.credentials.embedding-api-key");
  private static final String SECRET_TEXT = "Secret-embed-text-abc Lisbon";
  private static final String OTHER_TEXT = "Other-embed-text-def Porto";

  private final JsonMapper mapper = JsonMapper.builder().build();
  private EmbeddingStubProvider stub;
  private OpenAiEmbeddingClient client;

  @BeforeEach
  void setUp() throws IOException {
    stub = new EmbeddingStubProvider();
    client = client(100);
  }

  @AfterEach
  void tearDown() {
    stub.close();
  }

  @Test
  void sendsTheEmbeddingsRequestWithBearerKeyModelInputAndDimensions() throws Exception {
    stub.respond(200, reply(vector(0, 1, 2)));

    client.embed(List.of(SECRET_TEXT), EmbeddingInputType.DOCUMENT);

    EmbeddingStubProvider.RecordedRequest sent = stub.lastRequest();
    assertThat(sent.path()).isEqualTo("/v1/embeddings");
    assertThat(sent.method()).isEqualTo("POST");
    assertThat(sent.header("authorization")).isEqualTo("Bearer " + KEY);
    JsonNode body = mapper.readTree(sent.body());
    assertThat(body.path("model").asString()).isEqualTo("text-embedding-3-small");
    assertThat(body.path("dimensions").asInt()).isEqualTo(3);
    assertThat(body.path("input").path(0).asString()).isEqualTo(SECRET_TEXT);
  }

  @Test
  void aDocumentCallSendsNoInputTypeField() throws Exception {
    stub.respond(200, reply(vector(1, 2, 3)));

    client.embed(List.of(SECRET_TEXT), EmbeddingInputType.DOCUMENT);

    assertThat(mapper.readTree(stub.lastRequest().body()).has("input_type")).isFalse();
  }

  @Test
  void aQueryCallSendsNoInputTypeField() throws Exception {
    stub.respond(200, reply(vector(1, 2, 3)));

    client.embed(List.of("where to eat in Kyoto"), EmbeddingInputType.QUERY);

    assertThat(mapper.readTree(stub.lastRequest().body()).has("input_type")).isFalse();
  }

  @Test
  void returnsOneVectorPerTextInInputOrderEvenWhenTheReplyIsUnordered() {
    stub.respond(200, replyUnordered(new float[] {4, 5, 6}, new float[] {1, 2, 3}));

    List<float[]> vectors =
        client.embed(List.of(SECRET_TEXT, OTHER_TEXT), EmbeddingInputType.DOCUMENT);

    assertThat(vectors).hasSize(2);
    assertThat(vectors.get(0)).containsExactly(1f, 2f, 3f);
    assertThat(vectors.get(1)).containsExactly(4f, 5f, 6f);
    assertThat(client.dimensions()).isEqualTo(3);
  }

  @Test
  void splitsALongListIntoBatchesOfTheConfiguredSizeAndKeepsOrder() {
    OpenAiEmbeddingClient batched = client(2);
    stub.queueReply(reply(vector(1, 1, 1), vector(2, 2, 2)));
    stub.queueReply(reply(vector(3, 3, 3)));

    List<float[]> vectors = batched.embed(List.of("a", "b", "c"), EmbeddingInputType.QUERY);

    assertThat(vectors).hasSize(3);
    assertThat(vectors.get(2)).containsExactly(3f, 3f, 3f);
    assertThat(stub.lastRequest().body()).contains("\"c\"").doesNotContain("\"a\"");
  }

  @Test
  void aCallThatRunsPastTheTimeoutIsEmbeddingTimeout() {
    stub.delayEachAnswerBy(Duration.ofMillis(1500));
    stub.respond(200, reply(vector(1, 2, 3)));
    OpenAiEmbeddingClient impatient = client(100, Duration.ofMillis(200));

    assertRefused(impatient, List.of(OTHER_TEXT), EmbeddingErrorCode.EMBEDDING_TIMEOUT);
  }

  @Test
  void anUnauthorizedKeyIsEmbeddingRejected() {
    stub.respond(401, "{\"error\":{\"message\":\"Incorrect API key\"}}");

    assertRefused(client, List.of(OTHER_TEXT), EmbeddingErrorCode.EMBEDDING_REJECTED);
  }

  @Test
  void aServiceUnavailableIsEmbeddingUnavailable() {
    stub.respond(503, "{\"error\":{\"message\":\"Overloaded\"}}");

    assertRefused(client, List.of(OTHER_TEXT), EmbeddingErrorCode.EMBEDDING_UNAVAILABLE);
  }

  @Test
  void aVectorOfAnotherDimensionIsRefusedAsDimensionMismatch() {
    stub.respond(200, reply(new float[] {1, 2}));

    assertRefused(client, List.of(OTHER_TEXT), EmbeddingErrorCode.EMBEDDING_DIMENSION_MISMATCH);
  }

  @Test
  void aBlankTextIsRefusedBeforeAnyCall() {
    assertThatThrownBy(() -> client.embed(List.of("  "), EmbeddingInputType.DOCUMENT))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(stub.lastRequest()).isNull();
  }

  @Test
  void logsCarryTheProviderModelCountAndOutcomeButNeverTheKeyOrTheText() {
    Logger transportLog = (Logger) LoggerFactory.getLogger(EmbeddingHttpTransport.class);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    transportLog.addAppender(appender);
    try {
      stub.respond(200, reply(vector(1, 2, 3)));

      client.embed(List.of(SECRET_TEXT), EmbeddingInputType.DOCUMENT);

      List<String> lines = appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
      assertThat(lines).anySatisfy(line -> assertThat(line).contains("provider=openai"));
      assertThat(lines)
          .anySatisfy(line -> assertThat(line).contains("model=text-embedding-3-small"));
      assertThat(lines).anySatisfy(line -> assertThat(line).contains("count=1"));
      assertThat(lines).anySatisfy(line -> assertThat(line).contains("outcome=ok"));
      assertThat(lines).allSatisfy(line -> assertThat(line).doesNotContain(KEY));
      assertThat(lines).allSatisfy(line -> assertThat(line).doesNotContain(SECRET_TEXT));
    } finally {
      transportLog.detachAppender(appender);
    }
  }

  private OpenAiEmbeddingClient client(int batchSize) {
    return client(batchSize, Duration.ofSeconds(5));
  }

  private OpenAiEmbeddingClient client(int batchSize, Duration timeout) {
    ProviderSettings settings =
        new ProviderSettings(stub.baseUrl(), "text-embedding-3-small", 3, KEY, timeout, batchSize);
    return new OpenAiEmbeddingClient(settings, mapper, new EmbeddingHttpTransport());
  }

  private void assertRefused(
      EmbeddingClient target, List<String> texts, EmbeddingErrorCode expected) {
    assertThatThrownBy(() -> target.embed(texts, EmbeddingInputType.DOCUMENT))
        .isInstanceOfSatisfying(
            EmbeddingException.class, failure -> assertThat(failure.code()).isEqualTo(expected));
  }

  private static float[] vector(float a, float b, float c) {
    return new float[] {a, b, c};
  }

  private static String reply(float[]... vectors) {
    StringBuilder data = new StringBuilder();
    for (int i = 0; i < vectors.length; i++) {
      if (i > 0) {
        data.append(',');
      }
      data.append(entry(i, vectors[i]));
    }
    return "{\"object\":\"list\",\"data\":[" + data + "],\"model\":\"text-embedding-3-small\"}";
  }

  private static String replyUnordered(float[] first, float[] second) {
    return "{\"object\":\"list\",\"data\":["
        + entry(1, first)
        + ","
        + entry(0, second)
        + "],\"model\":\"text-embedding-3-small\"}";
  }

  private static String entry(int index, float[] values) {
    StringBuilder numbers = new StringBuilder();
    for (int i = 0; i < values.length; i++) {
      if (i > 0) {
        numbers.append(',');
      }
      numbers.append(values[i]);
    }
    return "{\"object\":\"embedding\",\"index\":" + index + ",\"embedding\":[" + numbers + "]}";
  }
}
