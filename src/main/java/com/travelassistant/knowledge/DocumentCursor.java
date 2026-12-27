package com.travelassistant.knowledge;

import com.travelassistant.knowledge.KnowledgeDocumentStore.DocumentPosition;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * The opaque cursor of the document list (BR4.14). It encodes the loaded time and id of the last
 * row shown, as URL-safe Base64 without padding. A value that does not decode is refused as {@code
 * INVALID_CURSOR}.
 */
public final class DocumentCursor {

  private static final String SEPARATOR = "|";

  private DocumentCursor() {}

  /**
   * Encodes the position after a row.
   *
   * @param position the position
   * @return the cursor text
   */
  public static String encode(DocumentPosition position) {
    String raw = position.loadedAt() + SEPARATOR + position.documentId();
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Decodes a cursor.
   *
   * @param cursor the cursor text from the request
   * @return the position
   * @throws com.travelassistant.shared.ApiException 400 INVALID_CURSOR when it cannot be read
   */
  public static DocumentPosition decode(String cursor) {
    try {
      String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
      int split = raw.indexOf(SEPARATOR);
      if (split < 0) {
        throw KnowledgeErrors.invalidCursor();
      }
      return new DocumentPosition(
          Instant.parse(raw.substring(0, split)), UUID.fromString(raw.substring(split + 1)));
    } catch (RuntimeException malformed) {
      // Bad Base64, a time that does not parse, or an id that is not a UUID: all one refusal.
      throw KnowledgeErrors.invalidCursor();
    }
  }
}
