package com.travelassistant.llm;

/**
 * Stable codes for a failed provider call (change request 1, BR1.16). The codes are part of the
 * contract; callers map them to user-facing refusals.
 */
public enum LlmErrorCode {
  /**
   * The provider could not be reached, answered with a server error or rate limit, or sent no text.
   */
  LLM_UNAVAILABLE,
  /** The provider did not answer within the request's timeout. */
  LLM_TIMEOUT,
  /** The provider refused the request: bad request, bad credentials, or not found (other 4xx). */
  LLM_REJECTED
}
