package com.travelassistant.externalinfo;

/**
 * Stable codes for a failed online-source call (U5 code generation). They never reach an HTTP
 * client as an error: the online-information service turns each into an unavailable {@link Section}
 * inside a successful plan response (contract: SOURCE_UNAVAILABLE is not an error code).
 */
public enum ExternalInfoErrorCode {
  /** The source did not answer within the configured timeout. */
  EXTERNAL_TIMEOUT,
  /**
   * The source could not be reached, answered with a rate limit or a server error, or sent a reply
   * that could not be read.
   */
  EXTERNAL_UNAVAILABLE,
  /** The source refused the request: bad credentials, bad request, or another 4xx. */
  EXTERNAL_REJECTED,
  /** The source is not switched on in this environment, or it has no connection yet. */
  NOT_CONNECTED,
  /** The source answered, but it could not find the destination. */
  NOT_LOCATED
}
