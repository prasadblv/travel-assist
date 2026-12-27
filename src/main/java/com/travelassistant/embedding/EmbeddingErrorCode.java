package com.travelassistant.embedding;

/**
 * Stable codes for a failed embedding call (change request 2, Part A). The codes are part of the
 * contract; U4 maps them to user-facing refusals.
 */
public enum EmbeddingErrorCode {
  /**
   * The provider could not be reached, answered with a server error or rate limit, or sent a reply
   * that is not usable.
   */
  EMBEDDING_UNAVAILABLE,
  /** The provider did not answer within the configured timeout. */
  EMBEDDING_TIMEOUT,
  /** The provider refused the request: bad request, bad credentials, or not found (other 4xx). */
  EMBEDDING_REJECTED,
  /**
   * A vector does not have the configured dimension, or a collection was built with another
   * dimension. Switching provider or model changes the vector space: rebuild the collection.
   */
  EMBEDDING_DIMENSION_MISMATCH
}
