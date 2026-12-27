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
import tools.jackson.databind.json.JsonMapper;

/**
 * The Kimi adapter: the OpenAI wire format with Kimi's base URL and key (change request 1, B4). The
 * stub stands in for {@code https://api.moonshot.ai/v1}.
 */
class KimiLlmClientTest {

  private static final String KEY = TestSecrets.get("test.credentials.llm-api-key");

  private final JsonMapper mapper = JsonMapper.builder().build();
  private StubProvider stub;
  private KimiLlmClient client;

  @BeforeEach
  void setUp() throws IOException {
    stub = new StubProvider();
    client = new KimiLlmClient(stub.baseUrl() + "/v1", KEY, mapper, new LlmHttpTransport());
  }

  @AfterEach
  void tearDown() {
    stub.close();
  }

  @Test
  void usesTheChatCompletionsPathUnderTheConfiguredBaseWithTheKimiKey() {
    stub.respond(200, "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"Hi\"}}]}");

    assertThat(client.complete(request("Hello"))).isEqualTo("Hi");

    StubProvider.RecordedRequest sent = stub.lastRequest();
    assertThat(sent.path()).isEqualTo("/v1/chat/completions");
    assertThat(sent.header("authorization")).isEqualTo("Bearer " + KEY);
  }

  @Test
  void sendsTheModelAndTheReplyLimitInTheOpenAiFormat() throws Exception {
    stub.respond(200, "{\"choices\":[{\"message\":{\"content\":\"ok\"}}]}");

    client.complete(request("Hello"));

    var body = mapper.readTree(stub.lastRequest().body());
    assertThat(body.path("model").asString()).isEqualTo("kimi-test-model");
    assertThat(body.path("max_completion_tokens").asInt()).isEqualTo(128);
  }

  @Test
  void aReplyThatIsNotJsonIsLlmUnavailable() {
    stub.respond(200, "<html>gateway page</html>");

    assertRefused(request("Hello"), LlmErrorCode.LLM_UNAVAILABLE);
  }

  @Test
  void aTooManyRequestsAnswerIsLlmUnavailable() {
    stub.respond(429, "{\"error\":{\"message\":\"rate limited\"}}");

    assertRefused(request("Hello"), LlmErrorCode.LLM_UNAVAILABLE);
  }

  @Test
  void aBadRequestIsLlmRejected() {
    stub.respond(400, "{\"error\":{\"message\":\"model not found\"}}");

    assertRefused(request("Hello"), LlmErrorCode.LLM_REJECTED);
  }

  @Test
  void aCallThatRunsPastTheTimeoutIsLlmTimeout() {
    stub.delayEachAnswerBy(Duration.ofMillis(1500));
    stub.respond(200, "{\"choices\":[{\"message\":{\"content\":\"late\"}}]}");

    assertThatThrownBy(
            () ->
                client.complete(
                    new LlmRequest(
                        "",
                        List.of(new LlmMessage(LlmRole.USER, "Hello")),
                        "kimi-test-model",
                        128,
                        Duration.ofMillis(200))))
        .isInstanceOfSatisfying(
            LlmException.class,
            failure -> assertThat(failure.code()).isEqualTo(LlmErrorCode.LLM_TIMEOUT));
  }

  private void assertRefused(LlmRequest request, LlmErrorCode expected) {
    assertThatThrownBy(() -> client.complete(request))
        .isInstanceOfSatisfying(
            LlmException.class, failure -> assertThat(failure.code()).isEqualTo(expected));
  }

  private static LlmRequest request(String text) {
    return new LlmRequest(
        "",
        List.of(new LlmMessage(LlmRole.USER, text)),
        "kimi-test-model",
        128,
        Duration.ofSeconds(5));
  }
}
