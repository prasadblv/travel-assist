package com.travelassistant.knowledge;

/**
 * The vector index could not be reached or refused a request. The message names the operation and
 * the HTTP status when there is one; it never carries a key, a document text, or a query.
 */
public class VectorStoreException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message a safe summary
   */
  public VectorStoreException(String message) {
    super(message);
  }

  /**
   * Creates the exception with its cause.
   *
   * @param message a safe summary
   * @param cause the underlying failure
   */
  public VectorStoreException(String message, Throwable cause) {
    super(message, cause);
  }
}
