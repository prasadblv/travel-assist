package com.travelassistant.llm;

import java.net.URI;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The Claude adapter (Anthropic Messages API: POST {@code /v1/messages}, key in the {@code
 * x-api-key} header, reply as a list of content blocks, text in the blocks whose {@code type} is
 * {@code text}). The system prompt is a top-level field, not a message. Endpoint and headers
 * verified against the Anthropic Messages API reference (change request 1, code-summary).
 */
public final class AnthropicLlmClient implements LlmClient {

  /**
   * The API version header the Messages examples have used; the header is optional per the docs.
   */
  static final String API_VERSION = "2023-06-01";

  private static final String ENDPOINT_PATH = "/v1/messages";

  private final URI endpoint;
  private final String apiKey;
  private final JsonMapper mapper;
  private final LlmHttpTransport transport;

  /**
   * Creates the adapter.
   *
   * @param baseUrl the base URL, for example {@code https://api.anthropic.com}
   * @param apiKey the API key from the environment
   * @param mapper the JSON mapper
   * @param transport the HTTP transport
   */
  AnthropicLlmClient(String baseUrl, String apiKey, JsonMapper mapper, LlmHttpTransport transport) {
    this.endpoint = LlmJson.endpoint(baseUrl, ENDPOINT_PATH);
    this.apiKey = apiKey;
    this.mapper = mapper;
    this.transport = transport;
  }

  @Override
  public String complete(LlmRequest request) {
    String reply =
        transport.post(
            LlmProvider.ANTHROPIC,
            request.model(),
            endpoint,
            Map.of("x-api-key", apiKey, "anthropic-version", API_VERSION),
            requestBody(request),
            request.timeout());
    return LlmJson.requireText(replyText(reply), LlmProvider.ANTHROPIC);
  }

  private String requestBody(LlmRequest request) {
    ObjectNode root = mapper.createObjectNode();
    root.put("model", request.model());
    root.put("max_tokens", request.maxTokens());
    if (!request.systemPrompt().isBlank()) {
      root.put("system", request.systemPrompt());
    }
    ArrayNode messages = root.putArray("messages");
    for (LlmMessage message : request.messages()) {
      messages
          .addObject()
          .put("role", LlmJson.wireRole(message.role()))
          .put("content", message.text());
    }
    return mapper.writeValueAsString(root);
  }

  private String replyText(String reply) {
    JsonNode root = LlmJson.parseReply(mapper, reply, LlmProvider.ANTHROPIC);
    StringBuilder text = new StringBuilder();
    for (JsonNode block : root.path("content")) {
      if ("text".equals(block.path("type").asString(null))) {
        text.append(block.path("text").asString(""));
      }
    }
    return text.toString();
  }
}
