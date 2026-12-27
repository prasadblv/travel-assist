package com.travelassistant.embedding;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration under {@code app.embedding} (change request 2, Part A). The provider is chosen by
 * configuration (openai by default, or voyage); each provider has its own base URL, model,
 * dimension, API key, timeout, and batch size, mirroring {@code app.llm}. Keys come from
 * environment variables, never from source.
 *
 * @param provider the selected provider setting; {@code openai} by default
 * @param openai OpenAI settings
 * @param voyage Voyage AI settings
 */
@ConfigurationProperties(prefix = "app.embedding")
public record EmbeddingProperties(
    String provider, ProviderSettings openai, ProviderSettings voyage) {

  /**
   * Returns the settings block of one provider.
   *
   * @param provider the provider
   * @return its settings, or null when the block is absent from configuration
   */
  public ProviderSettings settingsFor(EmbeddingProvider provider) {
    return switch (provider) {
      case OPENAI -> openai;
      case VOYAGE -> voyage;
    };
  }

  /**
   * Settings of one provider.
   *
   * @param baseUrl the API base URL, including the version path
   * @param model the embedding model name
   * @param dimensions the vector dimension the collection is built with (fixed in configuration)
   * @param apiKey the API key; read from an environment variable and never logged
   * @param timeout the time allowed for one call
   * @param batchSize the most texts sent in one call
   */
  public record ProviderSettings(
      String baseUrl,
      String model,
      Integer dimensions,
      String apiKey,
      Duration timeout,
      Integer batchSize) {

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
          + ", dimensions="
          + dimensions
          + ", apiKey=<redacted>, timeout="
          + timeout
          + ", batchSize="
          + batchSize
          + "]";
    }
  }
}
