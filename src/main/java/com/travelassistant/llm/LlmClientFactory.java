package com.travelassistant.llm;

import com.travelassistant.llm.LlmProperties.ProviderSettings;
import java.net.URI;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Chooses the one chat model adapter from {@code app.llm.provider} (change request 1, BR1.15).
 * Startup stops with a clear message when the provider name is unknown, or when the chosen provider
 * lacks its API key, model, base URL, timeout, or reply limit. With the default {@code none} no
 * adapter is built and the walking-skeleton chat does not call a model.
 */
@Component
public class LlmClientFactory {

  private final LlmProvider provider;
  private final ProviderSettings settings;
  private final LlmClient client;

  /**
   * Chooses and builds the adapter.
   *
   * @param properties the {@code app.llm} settings
   * @param mapper the JSON mapper
   * @throws IllegalStateException when the provider or its settings are unusable
   */
  public LlmClientFactory(LlmProperties properties, JsonMapper mapper) {
    this.provider = LlmProvider.fromSetting(properties.provider()).orElse(null);
    if (provider == null) {
      this.settings = null;
      this.client = null;
      return;
    }
    this.settings = validate(provider, properties.settingsFor(provider));
    this.client = build(provider, settings, mapper, new LlmHttpTransport());
  }

  /**
   * Returns the selected provider.
   *
   * @return the provider, or empty when none is selected
   */
  public Optional<LlmProvider> provider() {
    return Optional.ofNullable(provider);
  }

  /**
   * Returns the validated settings of the selected provider (model, timeout, reply limit).
   *
   * @return the settings, or empty when none is selected
   */
  public Optional<ProviderSettings> settings() {
    return Optional.ofNullable(settings);
  }

  /**
   * Returns the adapter.
   *
   * @return the adapter, or empty when none is selected
   */
  public Optional<LlmClient> client() {
    return Optional.ofNullable(client);
  }

  /**
   * Returns the adapter, for a caller that needs a model.
   *
   * @return the adapter
   * @throws IllegalStateException when no provider is selected
   */
  public LlmClient requireClient() {
    if (client == null) {
      throw new IllegalStateException(
          "No chat model provider is configured: app.llm.provider is none.");
    }
    return client;
  }

  /**
   * Builds the adapter for a provider. Visible for tests, which supply their own transport.
   *
   * @param provider the provider
   * @param settings its validated settings
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   * @return the adapter
   */
  static LlmClient build(
      LlmProvider provider,
      ProviderSettings settings,
      JsonMapper mapper,
      LlmHttpTransport transport) {
    return switch (provider) {
      case ANTHROPIC ->
          new AnthropicLlmClient(settings.baseUrl(), settings.apiKey(), mapper, transport);
      case OPENAI -> new OpenAiLlmClient(settings.baseUrl(), settings.apiKey(), mapper, transport);
      case KIMI -> new KimiLlmClient(settings.baseUrl(), settings.apiKey(), mapper, transport);
    };
  }

  /**
   * Checks the settings of the chosen provider. Messages name the setting and the environment
   * variable, never the key value.
   *
   * @param provider the provider
   * @param settings its settings block, possibly absent
   * @return the settings, when they are usable
   * @throws IllegalStateException when a required setting is missing or malformed
   */
  static ProviderSettings validate(LlmProvider provider, ProviderSettings settings) {
    String prefix = "app.llm." + provider.setting();
    if (settings == null) {
      throw new IllegalStateException(
          prefix + " is not configured. The application will not start.");
    }
    if (isBlank(settings.apiKey())) {
      throw new IllegalStateException(
          prefix
              + ".api-key is empty; set "
              + provider.keyVariable()
              + " for the "
              + provider.setting()
              + " provider. The application will not start.");
    }
    if (isBlank(settings.model())) {
      throw new IllegalStateException(
          prefix
              + ".model is empty; set "
              + provider.modelVariable()
              + " for the "
              + provider.setting()
              + " provider. The application will not start.");
    }
    if (isBlank(settings.baseUrl()) || !isAbsoluteUri(settings.baseUrl())) {
      throw new IllegalStateException(
          prefix + ".base-url must be an absolute URL. The application will not start.");
    }
    if (settings.timeout() == null
        || settings.timeout().isZero()
        || settings.timeout().isNegative()) {
      throw new IllegalStateException(
          prefix + ".timeout must be positive. The application will not start.");
    }
    if (settings.maxTokens() <= 0) {
      throw new IllegalStateException(
          prefix + ".max-tokens must be positive. The application will not start.");
    }
    return settings;
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private static boolean isAbsoluteUri(String value) {
    try {
      return URI.create(value).isAbsolute();
    } catch (IllegalArgumentException malformed) {
      return false;
    }
  }
}
