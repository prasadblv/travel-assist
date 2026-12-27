package com.travelassistant.llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travelassistant.TestSecrets;
import com.travelassistant.llm.LlmProperties.ProviderSettings;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Provider selection and startup refusals (change request 1, BR1.15). */
class LlmClientFactoryTest {

  private static final String KEY = TestSecrets.get("test.credentials.llm-api-key");
  private static final JsonMapper MAPPER = JsonMapper.builder().build();

  @Test
  void noneSelectsNoProviderAndNoAdapter() {
    LlmClientFactory factory = new LlmClientFactory(properties("none"), MAPPER);

    assertThat(factory.provider()).isEmpty();
    assertThat(factory.client()).isEmpty();
    assertThat(factory.settings()).isEmpty();
    assertThatThrownBy(factory::requireClient)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("app.llm.provider is none");
  }

  @Test
  void aBlankSettingMeansNone() {
    assertThat(new LlmClientFactory(properties(""), MAPPER).provider()).isEmpty();
    assertThat(new LlmClientFactory(new LlmProperties(null, null, null, null), MAPPER).provider())
        .isEmpty();
  }

  @Test
  void anthropicSettingBuildsTheClaudeAdapter() {
    LlmClientFactory factory = new LlmClientFactory(properties("anthropic"), MAPPER);

    assertThat(factory.provider()).contains(LlmProvider.ANTHROPIC);
    assertThat(factory.requireClient()).isInstanceOf(AnthropicLlmClient.class);
    assertThat(factory.settings()).isPresent();
  }

  @Test
  void theSettingIgnoresCaseAndPicksOpenAiOrKimi() {
    assertThat(new LlmClientFactory(properties("OpenAI"), MAPPER).requireClient())
        .isInstanceOf(OpenAiLlmClient.class);
    assertThat(new LlmClientFactory(properties("kimi"), MAPPER).requireClient())
        .isInstanceOf(KimiLlmClient.class);
  }

  @Test
  void anUnknownProviderFailsAtStartupNamingTheAllowedValues() {
    assertThatThrownBy(() -> new LlmClientFactory(properties("gemini"), MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("gemini")
        .hasMessageContaining("none, anthropic, openai or kimi");
  }

  @Test
  void aChosenProviderWithoutItsKeyFailsAtStartupNamingTheVariableOnly() {
    ProviderSettings noKey = settings("https://api.anthropic.com", "claude-x", "", 1024);
    LlmProperties properties = new LlmProperties("anthropic", noKey, null, null);

    assertThatThrownBy(() -> new LlmClientFactory(properties, MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ANTHROPIC_API_KEY")
        .hasMessageNotContaining(KEY);
  }

  @Test
  void aChosenProviderWithoutItsModelFailsAtStartup() {
    ProviderSettings noModel = settings("https://api.openai.com/v1", "", KEY, 1024);
    LlmProperties properties = new LlmProperties("openai", null, noModel, null);

    assertThatThrownBy(() -> new LlmClientFactory(properties, MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("OPENAI_MODEL");
  }

  @Test
  void aBaseUrlThatIsNotAbsoluteFailsAtStartup() {
    ProviderSettings relative = settings("not a url", "kimi-x", KEY, 1024);
    LlmProperties properties = new LlmProperties("kimi", null, null, relative);

    assertThatThrownBy(() -> new LlmClientFactory(properties, MAPPER))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("base-url");
  }

  @Test
  void theSettingsPrintWithoutTheKey() {
    ProviderSettings settings = settings("https://api.anthropic.com", "claude-x", KEY, 1024);

    assertThat(settings.toString()).doesNotContain(KEY).contains("apiKey=<redacted>");
  }

  private static LlmProperties properties(String provider) {
    return new LlmProperties(
        provider,
        settings("https://api.anthropic.com", "claude-x", KEY, 1024),
        settings("https://api.openai.com/v1", "gpt-x", KEY, 1024),
        settings("https://api.moonshot.ai/v1", "kimi-x", KEY, 1024));
  }

  private static ProviderSettings settings(
      String baseUrl, String model, String key, int maxTokens) {
    return new ProviderSettings(baseUrl, model, key, Duration.ofSeconds(60), maxTokens);
  }
}
