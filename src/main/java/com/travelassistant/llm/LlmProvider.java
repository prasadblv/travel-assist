package com.travelassistant.llm;

import java.util.Optional;

/**
 * The chat model providers the service layer supports (change request 1). The setting name is the
 * value of {@code app.llm.provider}; the variables name the environment entries for the key and the
 * model.
 */
public enum LlmProvider {
  ANTHROPIC("anthropic", "ANTHROPIC_API_KEY", "ANTHROPIC_MODEL"),
  OPENAI("openai", "OPENAI_API_KEY", "OPENAI_MODEL"),
  KIMI("kimi", "KIMI_API_KEY", "KIMI_MODEL");

  /** The setting value that selects no provider (the walking-skeleton default). */
  static final String NONE = "none";

  private final String setting;
  private final String keyVariable;
  private final String modelVariable;

  LlmProvider(String setting, String keyVariable, String modelVariable) {
    this.setting = setting;
    this.keyVariable = keyVariable;
    this.modelVariable = modelVariable;
  }

  /**
   * Returns the value of {@code app.llm.provider} that selects this provider.
   *
   * @return the setting value, for example {@code anthropic}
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
   * Returns the environment variable that holds this provider's model name.
   *
   * @return the variable name
   */
  public String modelVariable() {
    return modelVariable;
  }

  /**
   * Reads {@code app.llm.provider}. A blank value or {@code none} selects no provider. Any other
   * value must name one of the providers, ignoring case; anything else stops startup.
   *
   * @param value the configured value
   * @return the provider, or empty when none is selected
   * @throws IllegalStateException when the value names no provider
   */
  public static Optional<LlmProvider> fromSetting(String value) {
    if (value == null || value.isBlank() || NONE.equalsIgnoreCase(value.trim())) {
      return Optional.empty();
    }
    String wanted = value.trim();
    for (LlmProvider provider : values()) {
      if (provider.setting.equalsIgnoreCase(wanted)) {
        return Optional.of(provider);
      }
    }
    throw new IllegalStateException(
        "app.llm.provider must be none, anthropic, openai or kimi; got '"
            + wanted
            + "'. The application will not start.");
  }
}
