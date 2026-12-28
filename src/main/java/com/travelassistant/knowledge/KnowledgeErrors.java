package com.travelassistant.knowledge;

import com.travelassistant.shared.ApiException;
import org.springframework.http.HttpStatus;

/**
 * The refusals of the knowledge base, with their stable codes (contract error table, U4 additions).
 * {@code EMBEDDING_UNAVAILABLE} and {@code VECTOR_STORE_UNAVAILABLE} are new codes, added by this
 * unit; they are additive and never rename an existing code (contract ownership rules).
 */
public final class KnowledgeErrors {

  private KnowledgeErrors() {}

  /**
   * A field is missing or outside its rule.
   *
   * @param field the field name
   * @param detail what is wrong, in plain words
   * @return the refusal
   */
  public static ApiException validation(String field, String detail) {
    return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", detail, field);
  }

  /**
   * The administrator test asked for a top k outside 1 to the maximum (BR4.13).
   *
   * @param maximum the largest accepted top k
   * @return the refusal
   */
  public static ApiException topKOutOfRange(int maximum) {
    return new ApiException(
        HttpStatus.BAD_REQUEST,
        "TOP_K_OUT_OF_RANGE",
        "Top k must be from 1 to " + maximum + ".",
        "topK");
  }

  /**
   * A cursor that cannot be read (contract error table).
   *
   * @return the refusal
   */
  public static ApiException invalidCursor() {
    return new ApiException(
        HttpStatus.BAD_REQUEST,
        "INVALID_CURSOR",
        "The page cursor is not valid. Start again from the first page.",
        "cursor");
  }

  /**
   * The document id is unknown, or was not a document id (contract error table).
   *
   * @return the refusal
   */
  public static ApiException notFound() {
    return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "No document has that id.");
  }

  /**
   * The embedding service did not embed the text (BR4.16). Nothing was saved.
   *
   * @return the refusal
   */
  public static ApiException embeddingUnavailable() {
    return new ApiException(
        HttpStatus.SERVICE_UNAVAILABLE,
        "EMBEDDING_UNAVAILABLE",
        "The embedding service did not answer. Nothing was saved; try again shortly.");
  }

  /**
   * The vector index could not be written or searched (BR4.16). Nothing was saved.
   *
   * @return the refusal
   */
  public static ApiException vectorStoreUnavailable() {
    return new ApiException(
        HttpStatus.SERVICE_UNAVAILABLE,
        "VECTOR_STORE_UNAVAILABLE",
        "The knowledge index did not answer. Nothing was saved; try again shortly.");
  }

  /**
   * The document was changed by another writer between the first read and the row lock. The staged
   * vectors are discarded and nothing changed.
   *
   * @return the refusal
   */
  public static ApiException concurrentUpdate() {
    return new ApiException(
        HttpStatus.CONFLICT,
        "CONCURRENT_UPDATE",
        "The document was changed by another administrator. Nothing was saved; try again.");
  }
}
