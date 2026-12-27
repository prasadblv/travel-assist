package com.travelassistant.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.TestSecrets;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The Claude adapter over the Anthropic Messages API (change request 1, B2). */
class AnthropicLlmClientTest {

  private static final String KEY = TestSecrets.get("test.credentials.llm-api-key");
  private static final String PROMPT = "You plan trips.";

  private final JsonMapper mapper = JsonMapper.builder().build();
  private StubProvider stub;
  private AnthropicLlmClient client;

  @BeforeEach
  void setUp() throws IOException {
    stub = new StubProvider();
    client = new AnthropicLlmClient(stub.baseUrl(), KEY, mapper, new LlmHttpTransport());
  }

  @AfterEach
  void tearDown() {
    stub.close();
  }

  @Test
  void sendsTheMessagesRequestWithTheKeyVersionSystemPromptAndMessages() throws Exception {
    stub.respond(200, reply("Hello"));

    client.complete(request(PROMPT, LlmRole.USER, "Plan a trip to Lisbon", 256, 5));

    StubProvider.RecordedRequest sent = stub.lastRequest();
    assertThat(sent.method()).isEqualTo("POST");
    assertThat(sent.path()).isEqualTo("/v1/messages");
    assertThat(sent.header("x-api-key")).isEqualTo(KEY);
    assertThat(sent.header("anthropic-version")).isEqualTo(AnthropicLlmClient.API_VERSION);
    JsonNode body = mapper.readTree(sent.body());
    assertThat(body.path("model").asString()).isEqualTo("claude-test-model");
    assertThat(body.path("max_tokens").asInt()).isEqualTo(256);
    assertThat(body.path("system").asString()).isEqualTo(PROMPT);
    assertThat(body.path("messages").path(0).path("role").asString()).isEqualTo("user");
    assertThat(body.path("messages").path(0).path("content").asString())
        .isEqualTo("Plan a trip to Lisbon");
  }

  @Test
  void joinsTheTextBlocksOfTheReplyAndSkipsOtherBlocks() {
    stub.respond(
        200,
        "{\"content\":[{\"type\":\"text\",\"text\":\"Hello\"},"
            + "{\"type\":\"tool_use\",\"id\":\"x\"},"
            + "{\"type\":\"text\",\"text\":\" there\"}]}");

    String text = client.complete(request(PROMPT, LlmRole.USER, "Hi", 64, 5));

    assertThat(text).isEqualTo("Hello there");
  }

  @Test
  void aRequestWithoutASystemPromptOmitsTheField() throws Exception {
    stub.respond(200, reply("Hi"));

    client.complete(request("", LlmRole.USER, "Hi", 64, 5));

    assertThat(mapper.readTree(stub.lastRequest().body()).has("system")).isFalse();
  }

  @Test
  void aCallThatRunsPastTheTimeoutIsLlmTimeout() {
    stub.delayEachAnswerBy(Duration.ofMillis(1500));
    stub.respond(200, reply("late"));

    assertRefused(request(PROMPT, LlmRole.USER, "Hi", 64, 0.2), LlmErrorCode.LLM_TIMEOUT);
  }

  @Test
  void aServerErrorIsLlmUnavailable() {
    stub.respond(500, "{\"type\":\"error\",\"error\":{\"type\":\"api_error\"}}");

    assertRefused(request(PROMPT, LlmRole.USER, "Hi", 64, 5), LlmErrorCode.LLM_UNAVAILABLE);
  }

  @Test
  void aRefusedRequestIsLlmRejected() {
    stub.respond(400, "{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\"}}");

    assertRefused(request(PROMPT, LlmRole.USER, "Hi", 64, 5), LlmErrorCode.LLM_REJECTED);
  }

  @Test
  void aReplyWithNoTextIsLlmUnavailable() {
    stub.respond(200, "{\"content\":[{\"type\":\"tool_use\",\"id\":\"x\"}]}");

    assertRefused(request(PROMPT, LlmRole.USER, "Hi", 64, 5), LlmErrorCode.LLM_UNAVAILABLE);
  }

  private void assertRefused(LlmRequest request, LlmErrorCode expected) {
    assertThatThrownBy(() -> client.complete(request))
        .isInstanceOfSatisfying(
            LlmException.class, failure -> assertThat(failure.code()).isEqualTo(expected));
  }

  static LlmRequest request(
      String prompt, LlmRole role, String text, int maxTokens, double timeoutSeconds) {
    return new LlmRequest(
        prompt,
        List.of(new LlmMessage(role, text)),
        "claude-test-model",
        maxTokens,
        Duration.ofMillis(Math.round(timeoutSeconds * 1000)));
  }

  private static String reply(String text) {
    return "{\"content\":[{\"type\":\"text\",\"text\":\"" + text + "\"}]}";
  }
}
