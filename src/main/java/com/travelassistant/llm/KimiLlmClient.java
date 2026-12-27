package com.travelassistant.llm;

import tools.jackson.databind.json.JsonMapper;

/**
 * The Kimi (Moonshot) adapter. Kimi is OpenAI-compatible, so it reuses the Chat Completions wire
 * format with its own base URL and key from {@code app.llm.kimi} (change request 1). The
 * international endpoint is {@code https://api.moonshot.ai/v1}.
 */
public final class KimiLlmClient extends OpenAiCompatibleLlmClient {

  /**
   * Creates the adapter.
   *
   * @param baseUrl the base URL, for example {@code https://api.moonshot.ai/v1}
   * @param apiKey the API key from the environment
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   */
  KimiLlmClient(String baseUrl, String apiKey, JsonMapper mapper, LlmHttpTransport transport) {
    super(LlmProvider.KIMI, baseUrl, apiKey, mapper, transport);
  }
}
