package com.travelassistant.shared;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.http.HttpStatus;

/**
 * Cursor paging for the lists of U3 (contract parameters {@code Limit} and {@code Cursor}). The
 * cursor is opaque: URL-safe Base64 of the creation time and id of the last row shown. A value that
 * does not decode is refused as {@code INVALID_CURSOR}; a page size outside 1 to 100 is refused as
 * {@code VALIDATION_FAILED} naming {@code limit}. The default page size is 20.
 */
public final class PageCursor {

  /** The page size when the request names none (contract). */
  public static final int DEFAULT_LIMIT = 20;

  /** The largest page size accepted (contract). */
  public static final int MAX_LIMIT = 100;

  private static final String SEPARATOR = "|";

  private PageCursor() {}

  /**
   * Encodes the position after a row.
   *
   * @param position the position
   * @return the cursor text
   */
  public static String encode(PagePosition position) {
    String raw = position.createdAt() + SEPARATOR + position.id();
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Decodes a cursor.
   *
   * @param cursor the cursor text from the request
   * @return the position
   * @throws ApiException 400 INVALID_CURSOR when the cursor cannot be read
   */
  public static PagePosition decode(String cursor) {
    try {
      String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
      int split = raw.indexOf(SEPARATOR);
      if (split < 0) {
        throw invalid();
      }
      return new PagePosition(
          Instant.parse(raw.substring(0, split)), UUID.fromString(raw.substring(split + 1)));
    } catch (RuntimeException malformed) {
      throw invalid();
    }
  }

  /**
   * Returns the page size for a request.
   *
   * @param requested the requested size, or null when none was given
   * @return the size, from 1 to 100; 20 when none was given
   * @throws ApiException 400 VALIDATION_FAILED naming {@code limit} when it is outside 1 to 100
   */
  public static int pageSize(Integer requested) {
    if (requested == null) {
      return DEFAULT_LIMIT;
    }
    if (requested < 1 || requested > MAX_LIMIT) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "VALIDATION_FAILED",
          "The page size must be from 1 to " + MAX_LIMIT + ".",
          "limit");
    }
    return requested;
  }

  private static ApiException invalid() {
    return new ApiException(
        HttpStatus.BAD_REQUEST,
        "INVALID_CURSOR",
        "The page cursor is not valid. Start again from the first page.",
        "cursor");
  }
}
