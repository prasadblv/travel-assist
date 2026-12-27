package com.travelassistant.embedding;

/**
 * A failed embedding call or a refused embedding configuration, with a stable code (change request
 * 2). The message is safe to log: it names the provider and the outcome and never carries the API
 * key or the embedded text.
 */
public class EmbeddingException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final transient EmbeddingErrorCode code;

  /**
   * Creates the exception.
   *
   * @param code the stable failure code
   * @param message a safe, human-readable summary
   */
  public EmbeddingException(EmbeddingErrorCode code, String message) {
    super(message);
    this.code = code;
  }

  /**
   * Returns the stable failure code.
   *
   * @return the code
   */
  public EmbeddingErrorCode code() {
    return code;
  }
}
