package com.travelassistant.llm;

/**
 * A failed call to a chat model provider, with a stable code (BR1.16). The message is safe to log:
 * it names the provider and the outcome and never carries the API key, the prompt, or the reply.
 */
public class LlmException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final transient LlmErrorCode code;

  /**
   * Creates the exception.
   *
   * @param code the stable failure code
   * @param message a safe, human-readable summary
   */
  public LlmException(LlmErrorCode code, String message) {
    super(message);
    this.code = code;
  }

  /**
   * Returns the stable failure code.
   *
   * @return the code
   */
  public LlmErrorCode code() {
    return code;
  }
}
