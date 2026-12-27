package com.travelassistant.llm;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration under {@code app.llm} (change request 1). The provider is chosen by configuration
 * (none, anthropic, openai, or kimi); each provider has its own base URL, model, API key, timeout,
 * and reply limit. Keys come from environment variables, never from source.
 *
 * @param provider the selected provider setting; {@code none} for the walking skeleton
 * @param anthropic Claude settings
 * @param openai OpenAI settings
 * @param kimi Kimi (Moonshot) settings
 */
@ConfigurationProperties(prefix = "app.llm")
public record LlmProperties(
    String provider, ProviderSettings anthropic, ProviderSettings openai, ProviderSettings kimi) {

  /**
   * Returns the settings block of one provider.
   *
   * @param provider the provider
   * @return its settings, or null when the block is absent from configuration
   */
  public ProviderSettings settingsFor(LlmProvider provider) {
    return switch (provider) {
      case ANTHROPIC -> anthropic;
      case OPENAI -> openai;
      case KIMI -> kimi;
    };
  }

  /**
   * Settings of one provider.
   *
   * @param baseUrl the API base URL, for example {@code https://api.anthropic.com}
   * @param model the model name the provider serves
   * @param apiKey the API key; read from an environment variable and never logged
   * @param timeout the time allowed for one call
   * @param maxTokens the reply length limit sent with each call
   */
  public record ProviderSettings(
      String baseUrl, String model, String apiKey, Duration timeout, int maxTokens) {

    /**
     * Prints the settings without the API key.
     *
     * @return a safe summary
     */
    @Override
    public String toString() {
      return "ProviderSettings[baseUrl="
          + baseUrl
          + ", model="
          + model
          + ", apiKey=<redacted>, timeout="
          + timeout
          + ", maxTokens="
          + maxTokens
          + "]";
    }
  }
}
