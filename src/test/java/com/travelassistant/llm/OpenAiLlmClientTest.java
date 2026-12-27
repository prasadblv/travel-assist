package com.travelassistant.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.travelassistant.TestSecrets;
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
 * The OpenAI adapter over the Chat Completions API (change request 1, B3). The log test proves the
 * key, the prompt, and the reply never reach a log line (BR1.16).
 */
class OpenAiLlmClientTest {

  private static final String KEY = TestSecrets.get("test.credentials.llm-api-key");
  private static final String PROMPT_TEXT = "Prompt-secret-text-abc plan Lisbon";
  private static final String REPLY_TEXT = "Reply-secret-text-xyz itinerary";

  private final JsonMapper mapper = JsonMapper.builder().build();
  private StubProvider stub;
  private OpenAiLlmClient client;

  @BeforeEach
  void setUp() throws IOException {
    stub = new StubProvider();
    client = new OpenAiLlmClient(stub.baseUrl() + "/v1", KEY, mapper, new LlmHttpTransport());
  }

  @AfterEach
  void tearDown() {
    stub.close();
  }

  @Test
  void sendsTheChatCompletionsRequestWithBearerKeyAndSystemMessage() throws Exception {
    stub.respond(200, reply("Hello"));

    client.complete(request("Be brief.", PROMPT_TEXT, 256, 5));

    StubProvider.RecordedRequest sent = stub.lastRequest();
    assertThat(sent.path()).isEqualTo("/v1/chat/completions");
    assertThat(sent.header("authorization")).isEqualTo("Bearer " + KEY);
    JsonNode body = mapper.readTree(sent.body());
    assertThat(body.path("model").asString()).isEqualTo("gpt-test-model");
    assertThat(body.path("max_completion_tokens").asInt()).isEqualTo(256);
    assertThat(body.path("messages").path(0).path("role").asString()).isEqualTo("system");
    assertThat(body.path("messages").path(0).path("content").asString()).isEqualTo("Be brief.");
    assertThat(body.path("messages").path(1).path("role").asString()).isEqualTo("user");
    assertThat(body.path("messages").path(1).path("content").asString()).isEqualTo(PROMPT_TEXT);
  }

  @Test
  void readsTheReplyFromTheFirstChoice() {
    stub.respond(200, reply(REPLY_TEXT));

    assertThat(client.complete(request("", "Plan it", 64, 5))).isEqualTo(REPLY_TEXT);
  }

  @Test
  void aCallThatRunsPastTheTimeoutIsLlmTimeout() {
    stub.delayEachAnswerBy(Duration.ofMillis(1500));
    stub.respond(200, reply("late"));

    assertRefused(request("", "Plan it", 64, 0.2), LlmErrorCode.LLM_TIMEOUT);
  }

  @Test
  void anUnauthorizedKeyIsLlmRejected() {
    stub.respond(
        401, "{\"error\":{\"message\":\"Incorrect API key\",\"type\":\"invalid_request_error\"}}");

    assertRefused(request("", "Plan it", 64, 5), LlmErrorCode.LLM_REJECTED);
  }

  @Test
  void aServiceUnavailableIsLlmUnavailable() {
    stub.respond(503, "{\"error\":{\"message\":\"Overloaded\"}}");

    assertRefused(request("", "Plan it", 64, 5), LlmErrorCode.LLM_UNAVAILABLE);
  }

  @Test
  void aProviderThatCannotBeReachedIsLlmUnavailable() throws IOException {
    String closedBase;
    try (StubProvider gone = new StubProvider()) {
      closedBase = gone.baseUrl();
    }
    OpenAiLlmClient unreachable =
        new OpenAiLlmClient(closedBase + "/v1", KEY, mapper, new LlmHttpTransport());

    assertThatThrownBy(() -> unreachable.complete(request("", "Plan it", 64, 5)))
        .isInstanceOfSatisfying(
            LlmException.class,
            failure -> assertThat(failure.code()).isEqualTo(LlmErrorCode.LLM_UNAVAILABLE));
  }

  @Test
  void logsCarryTheProviderModelAndOutcomeButNeverTheKeyPromptOrReply() {
    Logger transportLog = (Logger) LoggerFactory.getLogger(LlmHttpTransport.class);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    transportLog.addAppender(appender);
    try {
      stub.respond(200, reply(REPLY_TEXT));

      client.complete(request("Be brief.", PROMPT_TEXT, 64, 5));

      List<String> lines = appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
      assertThat(lines).anySatisfy(line -> assertThat(line).contains("provider=openai"));
      assertThat(lines).anySatisfy(line -> assertThat(line).contains("model=gpt-test-model"));
      assertThat(lines).allSatisfy(line -> assertThat(line).doesNotContain(KEY));
      assertThat(lines).allSatisfy(line -> assertThat(line).doesNotContain(PROMPT_TEXT));
      assertThat(lines).allSatisfy(line -> assertThat(line).doesNotContain(REPLY_TEXT));
    } finally {
      transportLog.detachAppender(appender);
    }
  }

  private void assertRefused(LlmRequest request, LlmErrorCode expected) {
    assertThatThrownBy(() -> client.complete(request))
        .isInstanceOfSatisfying(
            LlmException.class, failure -> assertThat(failure.code()).isEqualTo(expected));
  }

  private static LlmRequest request(String system, String text, int maxTokens, double seconds) {
    return new LlmRequest(
        system,
        List.of(new LlmMessage(LlmRole.USER, text)),
        "gpt-test-model",
        maxTokens,
        Duration.ofMillis(Math.round(seconds * 1000)));
  }

  private static String reply(String text) {
    return "{\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\",\"content\":\""
        + text
        + "\"},\"finish_reason\":\"stop\"}]}";
  }
}
