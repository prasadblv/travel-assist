package com.travelassistant.llm;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * One request to a chat model: the system prompt, the conversation so far, the model name, the
 * reply length limit, and the time allowed for the call. Immutable; the message list is copied.
 *
 * @param systemPrompt instructions for the model; may be empty, never null
 * @param messages the conversation, oldest first; at least one
 * @param model the provider's model name, from configuration
 * @param maxTokens the reply length limit; positive
 * @param timeout the time allowed for the whole call; positive
 */
public record LlmRequest(
    String systemPrompt, List<LlmMessage> messages, String model, int maxTokens, Duration timeout) {

  /** Validates the request. */
  public LlmRequest {
    Objects.requireNonNull(systemPrompt, "systemPrompt is required; use an empty string for none");
    messages = List.copyOf(Objects.requireNonNull(messages, "messages is required"));
    if (messages.isEmpty()) {
      throw new IllegalArgumentException("A model request needs at least one message.");
    }
    if (model == null || model.isBlank()) {
      throw new IllegalArgumentException("A model request needs a model name.");
    }
    if (maxTokens <= 0) {
      throw new IllegalArgumentException("maxTokens must be positive.");
    }
    Objects.requireNonNull(timeout, "timeout is required");
    if (timeout.isNegative() || timeout.isZero()) {
      throw new IllegalArgumentException("timeout must be positive.");
    }
  }
}
