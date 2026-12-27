package com.travelassistant.externalinfo;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads the JSON replies of the online sources. An unreadable reply is a failed call. */
final class ExternalReplies {

  private ExternalReplies() {}

  /**
   * Parses a reply body.
   *
   * @param mapper the JSON mapper
   * @param body the reply body
   * @param source the source's name, for the message
   * @return the parsed tree
   * @throws ExternalInfoException EXTERNAL_UNAVAILABLE when the body is not JSON
   */
  static JsonNode parse(JsonMapper mapper, String body, String source) {
    try {
      return mapper.readTree(body);
    } catch (JacksonException malformed) {
      throw malformed(source);
    }
  }

  /**
   * Builds the failure for a reply that does not have the expected shape.
   *
   * @param source the source's name
   * @return the exception, with code EXTERNAL_UNAVAILABLE
   */
  static ExternalInfoException malformed(String source) {
    return new ExternalInfoException(
        ExternalInfoErrorCode.EXTERNAL_UNAVAILABLE,
        source + " sent a reply that could not be read.");
  }
}
