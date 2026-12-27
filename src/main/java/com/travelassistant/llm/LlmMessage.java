package com.travelassistant.llm;

import java.util.Objects;

/**
 * One message of a model request: who wrote it and its text. The text is never logged (security
 * design: logs never carry prompts or message text).
 *
 * @param role the author
 * @param text the message text; must not be blank
 */
public record LlmMessage(LlmRole role, String text) {

  /** Validates the message. */
  public LlmMessage {
    Objects.requireNonNull(role, "role is required");
    if (text == null || text.isBlank()) {
      throw new IllegalArgumentException("An LLM message needs text.");
    }
  }
}
