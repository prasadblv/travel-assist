package com.travelassistant.llm;

import java.net.URI;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * JSON helpers shared by the adapters. A reply that is not JSON is a provider fault, not a crash.
 */
final class LlmJson {

  private LlmJson() {}

  /**
   * Parses a provider reply.
   *
   * @param mapper the JSON mapper
   * @param body the reply body
   * @param provider the provider, for the error message
   * @return the parsed tree
   * @throws LlmException LLM_UNAVAILABLE when the reply is not JSON
   */
  static JsonNode parseReply(JsonMapper mapper, String body, LlmProvider provider) {
    try {
      return mapper.readTree(body);
    } catch (JacksonException malformed) {
      throw new LlmException(
          LlmErrorCode.LLM_UNAVAILABLE, provider.setting() + " sent a reply that is not JSON.");
    }
  }

  /**
   * Joins a configured base URL and an endpoint path, without doubled slashes.
   *
   * @param baseUrl the base URL from configuration
   * @param path the endpoint path, starting with a slash
   * @return the full endpoint
   */
  static URI endpoint(String baseUrl, String path) {
    String trimmed = baseUrl;
    while (trimmed.endsWith("/")) {
      trimmed = trimmed.substring(0, trimmed.length() - 1);
    }
    return URI.create(trimmed + path);
  }

  /**
   * Returns the wire name of a role, which Claude, OpenAI, and Kimi all accept.
   *
   * @param role the role
   * @return {@code user} or {@code assistant}
   */
  static String wireRole(LlmRole role) {
    return role == LlmRole.USER ? "user" : "assistant";
  }

  /**
   * Returns the text of a reply, or fails when the provider sent none.
   *
   * @param text the text found in the reply, possibly null
   * @param provider the provider, for the error message
   * @return the text
   * @throws LlmException LLM_UNAVAILABLE when the text is missing or blank
   */
  static String requireText(String text, LlmProvider provider) {
    if (text == null || text.isBlank()) {
      throw new LlmException(
          LlmErrorCode.LLM_UNAVAILABLE, provider.setting() + " sent a reply with no text.");
    }
    return text;
  }
}
