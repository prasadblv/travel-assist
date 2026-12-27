package com.travelassistant.llm;

import java.net.URI;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The Chat Completions wire format (POST {@code /chat/completions}, Bearer key, reply in {@code
 * choices[0].message.content}). OpenAI and Kimi (Moonshot) both speak it; they differ only in the
 * provider, base URL, and key (change request 1). Requests send {@code max_completion_tokens},
 * which OpenAI's current models and Kimi accept.
 */
abstract class OpenAiCompatibleLlmClient implements LlmClient {

  private static final String ENDPOINT_PATH = "/chat/completions";

  private final LlmProvider provider;
  private final URI endpoint;
  private final String apiKey;
  private final JsonMapper mapper;
  private final LlmHttpTransport transport;

  /**
   * Creates the client.
   *
   * @param provider the provider this client calls
   * @param baseUrl the provider base URL, including its version path (for example {@code
   *     https://api.openai.com/v1})
   * @param apiKey the API key from the environment
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   */
  OpenAiCompatibleLlmClient(
      LlmProvider provider,
      String baseUrl,
      String apiKey,
      JsonMapper mapper,
      LlmHttpTransport transport) {
    this.provider = provider;
    this.endpoint = LlmJson.endpoint(baseUrl, ENDPOINT_PATH);
    this.apiKey = apiKey;
    this.mapper = mapper;
    this.transport = transport;
  }

  @Override
  public String complete(LlmRequest request) {
    String body = requestBody(request);
    String reply =
        transport.post(
            provider,
            request.model(),
            endpoint,
            Map.of("Authorization", "Bearer " + apiKey),
            body,
            request.timeout());
    return LlmJson.requireText(replyText(reply), provider);
  }

  private String requestBody(LlmRequest request) {
    ObjectNode root = mapper.createObjectNode();
    root.put("model", request.model());
    root.put("max_completion_tokens", request.maxTokens());
    ArrayNode messages = root.putArray("messages");
    if (!request.systemPrompt().isBlank()) {
      messages.addObject().put("role", "system").put("content", request.systemPrompt());
    }
    for (LlmMessage message : request.messages()) {
      messages
          .addObject()
          .put("role", LlmJson.wireRole(message.role()))
          .put("content", message.text());
    }
    return mapper.writeValueAsString(root);
  }

  private String replyText(String reply) {
    JsonNode root = LlmJson.parseReply(mapper, reply, provider);
    return root.path("choices").path(0).path("message").path("content").asString(null);
  }
}
