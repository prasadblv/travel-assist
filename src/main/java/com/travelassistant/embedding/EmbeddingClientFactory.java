package com.travelassistant.embedding;

import com.travelassistant.embedding.EmbeddingProperties.ProviderSettings;
import java.net.URI;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Chooses the one embedding adapter from {@code app.embedding.provider} (change request 2, Part A).
 * Startup stops with a clear message when the provider is unknown, or when the chosen provider
 * lacks its key, a model it serves, a supported dimension, an absolute base URL, a positive
 * timeout, or a batch size between 1 and 1,000. Messages name the setting and the variable, never
 * the key.
 */
@Component
public class EmbeddingClientFactory {

  private static final int MAX_BATCH = 1000;

  private final EmbeddingProvider provider;
  private final ProviderSettings settings;
  private final EmbeddingClient client;

  /**
   * Chooses and builds the adapter.
   *
   * @param properties the {@code app.embedding} settings
   * @param mapper the JSON mapper
   * @throws IllegalStateException when the provider or its settings are unusable
   */
  public EmbeddingClientFactory(EmbeddingProperties properties, JsonMapper mapper) {
    this.provider = EmbeddingProvider.fromSetting(properties.provider());
    this.settings = validate(provider, properties.settingsFor(provider));
    this.client = build(provider, settings, mapper, new EmbeddingHttpTransport());
  }

  /**
   * Returns the selected provider.
   *
   * @return the provider
   */
  public EmbeddingProvider provider() {
    return provider;
  }

  /**
   * Returns the validated settings of the selected provider, with the model default applied.
   *
   * @return the settings
   */
  public ProviderSettings settings() {
    return settings;
  }

  /**
   * Returns the adapter.
   *
   * @return the adapter; always present, because startup refuses an unusable provider
   */
  public EmbeddingClient client() {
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
  static EmbeddingClient build(
      EmbeddingProvider provider,
      ProviderSettings settings,
      JsonMapper mapper,
      EmbeddingHttpTransport transport) {
    return switch (provider) {
      case OPENAI -> new OpenAiEmbeddingClient(settings, mapper, transport);
      case VOYAGE -> new VoyageEmbeddingClient(settings, mapper, transport);
    };
  }

  /**
   * Checks the settings of the chosen provider and applies the model default when none is named.
   *
   * @param provider the provider
   * @param configured its settings block, possibly absent
   * @return the usable settings
   * @throws IllegalStateException when a setting is missing, unknown, or inconsistent
   */
  static ProviderSettings validate(EmbeddingProvider provider, ProviderSettings configured) {
    String prefix = "app.embedding." + provider.setting();
    if (configured == null) {
      throw new IllegalStateException(
          prefix + " is not configured. The application will not start.");
    }
    if (isBlank(configured.apiKey())) {
      throw new IllegalStateException(
          prefix
              + ".api-key is empty; set "
              + provider.keyVariable()
              + " for the embedding provider "
              + provider.setting()
              + ". The application will not start.");
    }
    String model =
        isBlank(configured.model()) ? provider.defaultModel() : configured.model().trim();
    if (!provider.knowsModel(model)) {
      throw new IllegalStateException(
          prefix
              + ".model '"
              + model
              + "' is not served by the "
              + provider.setting()
              + " provider. The application will not start.");
    }
    Integer dimensions = configured.dimensions();
    if (dimensions == null || !provider.supports(model, dimensions)) {
      throw new IllegalStateException(
          "EMBEDDING_DIMENSION_MISMATCH: "
              + prefix
              + ".dimensions is "
              + dimensions
              + " but model "
              + model
              + " serves "
              + provider.dimensionsFor(model)
              + ". The application will not start.");
    }
    if (isBlank(configured.baseUrl()) || !isAbsoluteUri(configured.baseUrl())) {
      throw new IllegalStateException(
          prefix + ".base-url must be an absolute URL. The application will not start.");
    }
    if (configured.timeout() == null
        || configured.timeout().isZero()
        || configured.timeout().isNegative()) {
      throw new IllegalStateException(
          prefix + ".timeout must be positive. The application will not start.");
    }
    Integer batch = configured.batchSize();
    if (batch == null || batch < 1 || batch > MAX_BATCH) {
      throw new IllegalStateException(
          prefix
              + ".batch-size must be between 1 and "
              + MAX_BATCH
              + ". The application will not start.");
    }
    return new ProviderSettings(
        configured.baseUrl(), model, dimensions, configured.apiKey(), configured.timeout(), batch);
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
