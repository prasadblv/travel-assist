package com.travelassistant.embedding;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The embedding providers the layer supports (change request 2, Part A). The setting is the value
 * of {@code app.embedding.provider}. Each provider names its key variable, its default model, and
 * the models and vector dimensions it supports; a configured pair outside that table stops startup.
 *
 * <p>Kimi (Moonshot) is not listed: its published API reference offers no embeddings endpoint
 * (checked 2026-12-25, code-summary.md), so no adapter is invented for it.
 */
public enum EmbeddingProvider {
  /** OpenAI Embeddings API; the default and the required model for the project. */
  OPENAI(
      "openai",
      "OPENAI_API_KEY",
      "text-embedding-3-small",
      Map.of("text-embedding-3-small", Set.of(1536))),
  /** Voyage AI, the provider Anthropic recommends for embeddings (Claude chat has none). */
  VOYAGE(
      "voyage",
      "VOYAGE_API_KEY",
      "voyage-4",
      Map.of(
          "voyage-4", Set.of(256, 512, 1024, 2048),
          "voyage-3.5", Set.of(256, 512, 1024, 2048)));

  private final String setting;
  private final String keyVariable;
  private final String defaultModel;
  private final Map<String, Set<Integer>> supported;

  EmbeddingProvider(
      String setting,
      String keyVariable,
      String defaultModel,
      Map<String, Set<Integer>> supported) {
    this.setting = setting;
    this.keyVariable = keyVariable;
    this.defaultModel = defaultModel;
    this.supported = supported;
  }

  /**
   * Returns the value of {@code app.embedding.provider} that selects this provider.
   *
   * @return the setting value, for example {@code voyage}
   */
  public String setting() {
    return setting;
  }

  /**
   * Returns the environment variable that holds this provider's API key.
   *
   * @return the variable name
   */
  public String keyVariable() {
    return keyVariable;
  }

  /**
   * Returns the model used when the configuration does not name one.
   *
   * @return the model name
   */
  public String defaultModel() {
    return defaultModel;
  }

  /**
   * Tells whether this provider serves a model at a dimension.
   *
   * @param model the model name
   * @param dimensions the vector dimension
   * @return true when the model is known and serves that dimension
   */
  public boolean supports(String model, int dimensions) {
    return supported.getOrDefault(model, Set.of()).contains(dimensions);
  }

  /**
   * Lists the dimensions a model serves, for an error message.
   *
   * @param model the model name
   * @return the dimensions in ascending order; empty when the model is unknown
   */
  public List<Integer> dimensionsFor(String model) {
    return supported.getOrDefault(model, Set.of()).stream().sorted().toList();
  }

  /**
   * Tells whether a model name is one this provider serves.
   *
   * @param model the model name
   * @return true when known
   */
  public boolean knowsModel(String model) {
    return supported.containsKey(model);
  }

  /**
   * Reads {@code app.embedding.provider}. Blank or unknown values stop startup; matching ignores
   * case.
   *
   * @param value the configured value
   * @return the provider
   * @throws IllegalStateException when the value names no provider
   */
  public static EmbeddingProvider fromSetting(String value) {
    Optional<EmbeddingProvider> found = Optional.empty();
    if (value != null) {
      for (EmbeddingProvider provider : values()) {
        if (provider.setting.equalsIgnoreCase(value.trim())) {
          found = Optional.of(provider);
        }
      }
    }
    return found.orElseThrow(
        () ->
            new IllegalStateException(
                "app.embedding.provider must be openai or voyage; got '"
                    + (value == null ? "" : value.trim())
                    + "'. The application will not start."));
  }
}
