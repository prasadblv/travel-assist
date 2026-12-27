package com.travelassistant.llm;

/**
 * The one operation every chat model provider offers: send a request and get the reply text. The
 * adapter for the configured provider (Claude, OpenAI, or Kimi) implements it. Later units (U3
 * Planning, U4 Knowledge) call it through {@link LlmClientFactory}.
 */
public interface LlmClient {

  /**
   * Sends one request to the provider and returns the reply text.
   *
   * @param request the request to send
   * @return the reply text, never blank
   * @throws LlmException with LLM_UNAVAILABLE, LLM_TIMEOUT, or LLM_REJECTED when the call fails
   */
  String complete(LlmRequest request);
}
