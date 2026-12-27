package com.travelassistant.identity;

/**
 * Request attribute names shared by the token filter, the entry point, and the request log. Values
 * are stable codes only, never token text or passwords (O1.2).
 */
public final class AuthRequestAttributes {

  /** Set to the refusal code (TOKEN_INVALID) when a presented token failed validation. */
  public static final String TOKEN_REFUSAL_CODE =
      AuthRequestAttributes.class.getName() + ".tokenRefusalCode";

  /** Set to the reason code (CREDENTIALS_INVALID) when a sign-in fails (O1.5). */
  public static final String SIGN_IN_FAILURE_REASON =
      AuthRequestAttributes.class.getName() + ".signInFailureReason";

  private AuthRequestAttributes() {}
}
