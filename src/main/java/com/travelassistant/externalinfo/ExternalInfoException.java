package com.travelassistant.externalinfo;

/**
 * A failed online-source call, with a stable code. The message is safe to log and to show: it names
 * the source and the outcome, and never carries an API key, a request URL, or a provider payload.
 */
public class ExternalInfoException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final transient ExternalInfoErrorCode code;

  /**
   * Creates the exception.
   *
   * @param code the stable failure code
   * @param message a safe, human-readable summary
   */
  public ExternalInfoException(ExternalInfoErrorCode code, String message) {
    super(message);
    this.code = code;
  }

  /**
   * Returns the stable failure code.
   *
   * @return the code
   */
  public ExternalInfoErrorCode code() {
    return code;
  }
}
