package com.travelassistant.llm;

import tools.jackson.databind.json.JsonMapper;

/**
 * The OpenAI adapter (Chat Completions API). Base URL and key come from {@code app.llm.openai}.
 * Endpoint and headers verified against the OpenAI API reference (change request 1, code-summary).
 */
public final class OpenAiLlmClient extends OpenAiCompatibleLlmClient {

  /**
   * Creates the adapter.
   *
   * @param baseUrl the base URL, for example {@code https://api.openai.com/v1}
   * @param apiKey the API key from the environment
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   */
  OpenAiLlmClient(String baseUrl, String apiKey, JsonMapper mapper, LlmHttpTransport transport) {
    super(LlmProvider.OPENAI, baseUrl, apiKey, mapper, transport);
  }
}
